package hu.horvath.autoclicker.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Point
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast
import hu.horvath.autoclicker.R
import hu.horvath.autoclicker.data.Profile
import hu.horvath.autoclicker.data.ProfileStore
import hu.horvath.autoclicker.engine.ClickEngine
import hu.horvath.autoclicker.engine.ClickPoint
import hu.horvath.autoclicker.engine.Coords
import hu.horvath.autoclicker.overlay.ControlPanelView
import hu.horvath.autoclicker.overlay.PointMarkerView
import hu.horvath.autoclicker.overlay.PointSettingsView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * Foreground service, ami a WindowManager-en keresztül kirakja a vezérlőpanelt
 * és a pontmarkereket, és a ClickEngine-t vezérli.
 */
class OverlayService : Service() {
    private lateinit var windowManager: WindowManager
    private lateinit var profileStore: ProfileStore
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val engine = ClickEngine(serviceScope)

    private var panel: ControlPanelView? = null
    private var settingsView: PointSettingsView? = null
    private val markers = mutableListOf<PointMarkerView>()
    private var profileName: String = Profile.DEFAULT_NAME

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        profileStore = ProfileStore(applicationContext)
        engine.driftListener = { measured, nominal ->
            Log.w(TAG, "Ciklusidő-drift: mért ${measured}ms, névleges ${nominal}ms")
        }
        serviceScope.launch {
            engine.isRunning.collect { running -> onEngineRunningChanged(running) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // startForeground azonnal, különben 5 mp után ANR-crash
        startForeground(NOTIFICATION_ID, buildNotification())
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (panel == null) {
            showPanel()
            restoreProfile()
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // A pontok normalizált koordinátán tárolódnak — forgatáskor újrapozicionálunk.
        val size = screenSize()
        markers.forEach { it.repositionTo(size) }
    }

    override fun onDestroy() {
        engine.stop()
        persistProfile()
        hideSettings()
        markers.forEach { runCatching { windowManager.removeView(it) } }
        markers.clear()
        panel?.let { runCatching { windowManager.removeView(it) } }
        panel = null
        isShowing.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    // ---- Overlay felépítés ----

    private fun showPanel() {
        val view = ControlPanelView(
            context = this,
            windowManager = windowManager,
            onStartStop = ::toggleClicking,
            onAddPoint = ::addNewPoint,
            onClose = { stopSelf() },
        )
        windowManager.addView(view, view.layoutParams())
        panel = view
        isShowing.value = true
    }

    private fun restoreProfile() {
        serviceScope.launch {
            val profile = profileStore.loadActiveProfile()
            profileName = profile.name
            val size = screenSize()
            profile.points.sortedBy { it.id }.forEach { addMarker(it, size) }
        }
    }

    private fun addMarker(point: ClickPoint, size: Point) {
        val marker = PointMarkerView(
            context = this,
            windowManager = windowManager,
            point = point,
            onMoved = ::onMarkerMoved,
            onTapped = ::showSettings,
        )
        windowManager.addView(marker, marker.layoutParamsFor(size))
        markers += marker
    }

    private fun addNewPoint() {
        if (engine.isRunning.value) return
        val nextId = (markers.maxOfOrNull { it.point.id } ?: 0) + 1
        val point = ClickPoint(id = nextId, xNorm = 0.5f, yNorm = 0.5f)
        addMarker(point, screenSize())
        persistProfile()
    }

    private fun onMarkerMoved(marker: PointMarkerView) {
        val size = screenSize()
        val center = marker.centerOnScreen()
        marker.point = marker.point.copy(
            xNorm = Coords.toNorm(center.x, size.x),
            yNorm = Coords.toNorm(center.y, size.y),
        )
        persistProfile()
    }

    private fun showSettings(marker: PointMarkerView) {
        if (engine.isRunning.value) return
        hideSettings()
        val view = PointSettingsView(
            context = this,
            point = marker.point,
            onSave = { updated ->
                marker.point = updated
                marker.refreshLabel()
                hideSettings()
                persistProfile()
            },
            onDelete = {
                hideSettings()
                removeMarker(marker)
            },
        )
        windowManager.addView(view, view.layoutParams())
        settingsView = view
    }

    private fun hideSettings() {
        settingsView?.let { runCatching { windowManager.removeView(it) } }
        settingsView = null
    }

    private fun removeMarker(marker: PointMarkerView) {
        runCatching { windowManager.removeView(marker) }
        markers.remove(marker)
        // Újraszámozás, hogy ne maradjon lyuk a sorszámokban
        markers.sortBy { it.point.id }
        markers.forEachIndexed { index, m ->
            m.point = m.point.copy(id = index + 1)
            m.refreshLabel()
        }
        persistProfile()
    }

    // ---- Kattintás vezérlés ----

    private fun toggleClicking() {
        if (engine.isRunning.value) {
            engine.stop()
        } else {
            startClicking()
        }
    }

    private fun startClicking() {
        val service = ClickAccessibilityService.instance
        if (service == null) {
            Toast.makeText(this, R.string.accessibility_service_label, Toast.LENGTH_LONG).show()
            return
        }
        val points = markers.map { it.point }
        if (points.none { it.enabled }) return
        hideSettings()
        persistProfile()
        engine.start(points, clickerFor(service))
    }

    private fun clickerFor(service: ClickAccessibilityService): ClickEngine.Clicker {
        fun pixelX(point: ClickPoint) = Coords.toPixel(point.xNorm, screenSize().x).toFloat()
        fun pixelY(point: ClickPoint) = Coords.toPixel(point.yNorm, screenSize().y).toFloat()
        return object : ClickEngine.Clicker {
            override suspend fun tap(point: ClickPoint) {
                service.tap(pixelX(point), pixelY(point), point.holdMs)
            }

            override suspend fun startHold(point: ClickPoint) {
                service.startHold(point.id, pixelX(point), pixelY(point))
            }

            override suspend fun stopHold(point: ClickPoint) {
                service.stopHold(point.id)
            }
        }
    }

    private fun onEngineRunningChanged(running: Boolean) {
        // Futás alatt a markerek nem foghatnak touch-ot, különben a saját
        // overlay-ünkön landolna a gesture.
        markers.forEach { it.setTouchable(!running) }
        panel?.setRunningUi(running)
        if (!running) {
            // Védőháló: leálláskor minden tartott pont garantáltan elengedésre
            // kerül, akkor is, ha az engine-oldali stopHold valamiért elakadt.
            ClickAccessibilityService.instance?.let { service ->
                serviceScope.launch { runCatching { service.releaseAllHolds() } }
            }
        }
    }

    // ---- Perzisztencia / notification ----

    private fun persistProfile() {
        val points = markers.map { it.point }.sortedBy { it.id }
        val profile = Profile(name = profileName, points = points)
        serviceScope.launch { profileStore.saveProfile(profile) }
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        )
        manager.createNotificationChannel(channel)

        val stopIntent = Intent(this, OverlayService::class.java).setAction(ACTION_STOP)
        val stopPending = PendingIntent.getService(
            this,
            0,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(null, getString(R.string.notification_action_stop), stopPending).build(),
            )
            .build()
    }

    private fun screenSize(): Point {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            Point(bounds.width(), bounds.height())
        } else {
            @Suppress("DEPRECATION")
            Point().also { windowManager.defaultDisplay.getRealSize(it) }
        }
    }

    companion object {
        const val ACTION_STOP = "hu.horvath.autoclicker.action.STOP"
        private const val CHANNEL_ID = "autoclicker_status"
        private const val NOTIFICATION_ID = 1
        private const val TAG = "OverlayService"

        /** A MainActivity ebből tudja, fut-e már az overlay. */
        val isShowing = MutableStateFlow(false)

        fun start(context: Context) {
            context.startForegroundService(Intent(context, OverlayService::class.java))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, OverlayService::class.java).setAction(ACTION_STOP))
        }

        /** Overlay ablak alap layout paraméterei. */
        fun baseLayoutParams(): WindowManager.LayoutParams {
            return WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
            }
        }
    }
}
