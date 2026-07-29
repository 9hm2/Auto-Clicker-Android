package hu.horvath.autoclicker.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Point
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.core.content.ContextCompat
import hu.horvath.autoclicker.R
import hu.horvath.autoclicker.engine.ClickPoint
import hu.horvath.autoclicker.engine.Coords
import hu.horvath.autoclicker.service.OverlayService
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Számozott kör-marker, drag-gel mozgatható; koppintásra beállítópanel nyílik.
 * Futás alatt FLAG_NOT_TOUCHABLE-re vált, hogy a gesture ne rajta landoljon.
 */
@SuppressLint("ViewConstructor")
class PointMarkerView(
    context: Context,
    private val windowManager: WindowManager,
    var point: ClickPoint,
    private val onMoved: (PointMarkerView) -> Unit,
    private val onTapped: (PointMarkerView) -> Unit,
) : TextView(context) {
    private val params = OverlayService.baseLayoutParams()
    private val sizePx = (SIZE_DP * resources.displayMetrics.density).roundToInt()
    private val touchSlopPx = TOUCH_SLOP_DP * resources.displayMetrics.density

    init {
        background = ContextCompat.getDrawable(context, R.drawable.bg_marker)
        setTextColor(ContextCompat.getColor(context, R.color.marker_text))
        gravity = Gravity.CENTER
        textSize = TEXT_SIZE_SP
        refreshLabel()
        setOnTouchListener(DragListener())
    }

    fun layoutParamsFor(screenSize: Point): WindowManager.LayoutParams {
        params.width = sizePx
        params.height = sizePx
        applyPosition(screenSize)
        return params
    }

    fun refreshLabel() {
        // A ∞ jelzi, hogy a pont folyamatos nyomva tartásra van állítva
        text = if (point.continuousHold) "${point.id}∞" else point.id.toString()
        alpha = if (point.enabled) 1f else DISABLED_ALPHA
    }

    /** A marker középpontja képernyő-koordinátában. */
    fun centerOnScreen(): Point = Point(params.x + sizePx / 2, params.y + sizePx / 2)

    /** Forgatás után: normalizált koordinátából új pixel-pozíció. */
    fun repositionTo(screenSize: Point) {
        applyPosition(screenSize)
        windowManager.updateViewLayout(this, params)
    }

    fun setTouchable(touchable: Boolean) {
        val flag = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        val newFlags = if (touchable) params.flags and flag.inv() else params.flags or flag
        if (newFlags != params.flags) {
            params.flags = newFlags
            windowManager.updateViewLayout(this, params)
        }
    }

    private fun applyPosition(screenSize: Point) {
        params.x = Coords.toPixel(point.xNorm, screenSize.x) - sizePx / 2
        params.y = Coords.toPixel(point.yNorm, screenSize.y) - sizePx / 2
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
                        windowManager.updateViewLayout(this@PointMarkerView, params)
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    if (dragging) {
                        onMoved(this@PointMarkerView)
                    } else {
                        v.performClick()
                        onTapped(this@PointMarkerView)
                    }
                    return true
                }
                else -> return false
            }
        }
    }

    private companion object {
        const val SIZE_DP = 44
        const val TEXT_SIZE_SP = 16f
        const val TOUCH_SLOP_DP = 8
        const val DISABLED_ALPHA = 0.4f
    }
}
