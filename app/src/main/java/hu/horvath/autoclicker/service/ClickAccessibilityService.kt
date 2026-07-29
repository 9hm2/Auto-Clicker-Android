package hu.horvath.autoclicker.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.accessibilityservice.GestureDescription.StrokeDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import hu.horvath.autoclicker.engine.ClickPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.resume

/**
 * A gesztusokat végrehajtó szolgáltatás. AccessibilityService-hez nem lehet
 * bind-olni, ezért statikus instance-on keresztül érjük el — a rendszer
 * garantálja, hogy egyszerre legfeljebb egy példány él.
 *
 * A folyamatos nyomva tartás dispatchGesture-rel csak láncolt szegmensekkel
 * oldható meg (continueStroke), és mivel egy új dispatch megszakítaná a
 * folyamatban lévő gesztust, a kattintásokat és a tartott ujjakat ugyanabba
 * a GestureDescription-be kell fésülni. Ezt a [dispatchWithHolds] végzi.
 */
class ClickAccessibilityService : AccessibilityService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val gestureMutex = Mutex()
    private val holds = LinkedHashMap<Int, Hold>()
    private var keepAliveJob: Job? = null

    /** Egy folyamatosan tartott ujj. Null stroke → új láncot kell kezdeni. */
    private class Hold(val path: Path) {
        var stroke: StrokeDescription? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    /** Egyszerű, nem várakozó tap — a MainActivity teszt-gombjához. */
    fun click(x: Float, y: Float, holdMs: Long): Boolean {
        val duration = holdMs.coerceIn(ClickPoint.MIN_HOLD_MS, ClickPoint.MAX_HOLD_MS)
        val gesture = GestureDescription.Builder()
            .addStroke(StrokeDescription(pathAt(x, y), 0, duration))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    /** Tap, ami az esetleges tartott ujjakkal közös gesztusban megy ki. */
    suspend fun tap(x: Float, y: Float, holdMs: Long) {
        val duration = holdMs.coerceIn(ClickPoint.MIN_HOLD_MS, ClickPoint.MAX_HOLD_MS)
        dispatchWithHolds(pathAt(x, y), duration)
    }

    /** Lenyomja és a [stopHold]-ig nyomva tartja a pontot. */
    suspend fun startHold(id: Int, x: Float, y: Float) {
        gestureMutex.withLock { holds[id] = Hold(pathAt(x, y)) }
        ensureKeepAlive()
    }

    suspend fun stopHold(id: Int) {
        gestureMutex.withLock {
            val hold = holds.remove(id) ?: return
            val stroke = hold.stroke ?: return
            // Felemelés: 1 ms-os, nem folytatódó záró szegmens
            runCatching {
                val lift = stroke.continueStroke(hold.path, 0, 1, false)
                awaitDispatch(GestureDescription.Builder().addStroke(lift).build())
            }
        }
    }

    /**
     * A tartott ujjak következő szegmensét — és opcionálisan egy tap stroke-ot —
     * egyetlen gesztusként küldi ki. Megszakadt gesztus után a lánc újraindul
     * (az ujj egy pillanatra felemelkedik, majd újra lenyomódik).
     */
    private suspend fun dispatchWithHolds(tapPath: Path?, tapDurationMs: Long): Boolean = gestureMutex.withLock {
        val builder = GestureDescription.Builder()
        var strokeCount = 0
        val continued = mutableListOf<Pair<Hold, StrokeDescription>>()
        holds.values.forEach { hold ->
            val next = hold.stroke?.let { previous ->
                runCatching {
                    previous.continueStroke(hold.path, 0, HOLD_SEGMENT_MS, true)
                }.getOrNull()
            } ?: StrokeDescription(hold.path, 0, HOLD_SEGMENT_MS, true)
            builder.addStroke(next)
            continued += hold to next
            strokeCount++
        }
        if (tapPath != null) {
            builder.addStroke(StrokeDescription(tapPath, 0, tapDurationMs))
            strokeCount++
        }
        if (strokeCount == 0) return true
        val completed = awaitDispatch(builder.build())
        continued.forEach { (hold, next) -> hold.stroke = if (completed) next else null }
        completed
    }

    /** Amíg van tartott ujj, szegmensenként újraküldi a folytatást. */
    private fun ensureKeepAlive() {
        if (keepAliveJob?.isActive == true) return
        keepAliveJob = serviceScope.launch {
            while (isActive) {
                val hasHolds = gestureMutex.withLock { holds.isNotEmpty() }
                if (!hasHolds) break
                val completed = dispatchWithHolds(null, 0)
                if (!completed) {
                    delay(RETRY_DELAY_MS)
                }
            }
        }
    }

    private suspend fun awaitDispatch(gesture: GestureDescription): Boolean = suspendCancellableCoroutine { continuation ->
        val callback = object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                if (continuation.isActive) continuation.resume(true)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                if (continuation.isActive) continuation.resume(false)
            }
        }
        val dispatched = dispatchGesture(gesture, callback, null)
        if (!dispatched && continuation.isActive) {
            continuation.resume(false)
        }
    }

    private fun pathAt(x: Float, y: Float): Path = Path().apply { moveTo(x.coerceAtLeast(0f), y.coerceAtLeast(0f)) }

    companion object {
        @Volatile
        var instance: ClickAccessibilityService? = null
            private set

        val isConnected: Boolean
            get() = instance != null

        /** Egy tartás-szegmens hossza; a tapok legfeljebb ennyit várnak a sorukra. */
        private const val HOLD_SEGMENT_MS = 250L
        private const val RETRY_DELAY_MS = 250L
    }
}
