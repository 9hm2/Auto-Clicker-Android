package hu.horvath.autoclicker.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.LayoutInflater
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import hu.horvath.autoclicker.R
import hu.horvath.autoclicker.engine.ClickPoint

/**
 * Egy pont paramétereinek szerkesztője. Külön overlay ablak, ami fókuszálható,
 * hogy az EditText-ekhez feljöjjön a billentyűzet.
 */
@SuppressLint("ViewConstructor")
class PointSettingsView(
    context: Context,
    point: ClickPoint,
    onSave: (ClickPoint) -> Unit,
    onDelete: () -> Unit,
) : FrameLayout(context) {
    init {
        LayoutInflater.from(context).inflate(R.layout.view_point_settings, this, true)
        findViewById<TextView>(R.id.txtTitle).text =
            context.getString(R.string.point_settings_title, point.id)
        val editDelay = findViewById<EditText>(R.id.editDelay)
        val editHold = findViewById<EditText>(R.id.editHold)
        val checkContinuous = findViewById<CheckBox>(R.id.checkContinuous)
        val checkEnabled = findViewById<CheckBox>(R.id.checkEnabled)
        editDelay.setText(point.delayMs.toString())
        editHold.setText(point.holdMs.toString())
        checkContinuous.isChecked = point.continuousHold
        checkEnabled.isChecked = point.enabled

        // Folyamatos tartásnál a késleltetés/tartás mezőknek nincs szerepe
        fun refreshFieldStates() {
            val editable = !checkContinuous.isChecked
            editDelay.isEnabled = editable
            editHold.isEnabled = editable
        }
        refreshFieldStates()
        checkContinuous.setOnCheckedChangeListener { _, _ -> refreshFieldStates() }

        findViewById<Button>(R.id.btnOk).setOnClickListener {
            val delay = editDelay.text.toString().toLongOrNull() ?: point.delayMs
            val hold = editHold.text.toString().toLongOrNull() ?: point.holdMs
            onSave(
                point.copy(
                    delayMs = delay.coerceIn(ClickPoint.MIN_DELAY_MS, ClickPoint.MAX_DELAY_MS),
                    holdMs = hold.coerceIn(ClickPoint.MIN_HOLD_MS, ClickPoint.MAX_HOLD_MS),
                    enabled = checkEnabled.isChecked,
                    continuousHold = checkContinuous.isChecked,
                ),
            )
        }
        findViewById<Button>(R.id.btnDelete).setOnClickListener { onDelete() }
    }

    /** Fókuszálható ablak (nincs FLAG_NOT_FOCUSABLE), középre igazítva. */
    fun layoutParams(): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            0,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
        }
    }
}
