package hu.horvath.autoclicker.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import hu.horvath.autoclicker.R
import hu.horvath.autoclicker.service.OverlayService
import kotlin.math.abs

/**
 * Drag-elhető vezérlősáv: start/stop, új pont, bezárás.
 * A drag a panel hátterén működik; 8dp elmozdulás alatt kattintásnak számít.
 */
@SuppressLint("ViewConstructor")
class ControlPanelView(
    context: Context,
    private val windowManager: WindowManager,
    private val onStartStop: () -> Unit,
    private val onAddPoint: () -> Unit,
    private val onClose: () -> Unit,
) : FrameLayout(context) {
    private val params = OverlayService.baseLayoutParams().apply {
        x = INITIAL_X
        y = INITIAL_Y
    }
    private val btnStartStop: ImageButton
    private val touchSlopPx = TOUCH_SLOP_DP * resources.displayMetrics.density

    init {
        LayoutInflater.from(context).inflate(R.layout.view_control_panel, this, true)
        btnStartStop = findViewById(R.id.btnStartStop)
        btnStartStop.setOnClickListener { onStartStop() }
        findViewById<ImageButton>(R.id.btnAddPoint).setOnClickListener { onAddPoint() }
        findViewById<ImageButton>(R.id.btnClose).setOnClickListener { onClose() }
        setOnTouchListener(DragListener())
    }

    fun layoutParams(): WindowManager.LayoutParams = params

    fun setRunningUi(running: Boolean) {
        btnStartStop.setImageResource(if (running) R.drawable.ic_stop else R.drawable.ic_play)
        btnStartStop.contentDescription =
            context.getString(if (running) R.string.overlay_stop else R.string.overlay_start)
        // Futás alatt félig áttetsző, hogy ne takarjon
        alpha = if (running) RUNNING_ALPHA else 1f
    }

    private inner class DragListener : OnTouchListener {
        private var startX = 0
        private var startY = 0
        private var touchStartX = 0f
        private var touchStartY = 0f
        private var dragging = false

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    dragging = false
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchStartX
                    val dy = event.rawY - touchStartY
                    if (!dragging && (abs(dx) > touchSlopPx || abs(dy) > touchSlopPx)) {
                        dragging = true
                    }
                    if (dragging) {
                        params.x = startX + dx.toInt()
                        params.y = startY + dy.toInt()
                        windowManager.updateViewLayout(this@ControlPanelView, params)
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragging) {
                        v.performClick()
                    }
                    return true
                }
                else -> return false
            }
        }
    }

    private companion object {
        const val TOUCH_SLOP_DP = 8
        const val INITIAL_X = 24
        const val INITIAL_Y = 200
        const val RUNNING_ALPHA = 0.5f
    }
}
