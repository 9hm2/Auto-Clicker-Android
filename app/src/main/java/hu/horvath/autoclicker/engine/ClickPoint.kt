package hu.horvath.autoclicker.engine

import kotlinx.serialization.Serializable

/**
 * Egy kattintási pont. A koordináták normalizáltak (0..1), hogy
 * képernyőforgatás és eltérő felbontás után is a helyükön maradjanak.
 */
@Serializable
data class ClickPoint(
    val id: Int,
    val xNorm: Float,
    val yNorm: Float,
    val delayMs: Long = DEFAULT_DELAY_MS,
    val holdMs: Long = DEFAULT_HOLD_MS,
    val enabled: Boolean = true,
    /** Ha igaz, a pont a futás teljes ideje alatt folyamatosan nyomva van tartva. */
    val continuousHold: Boolean = false,
) {
    companion object {
        const val DEFAULT_DELAY_MS = 500L
        const val DEFAULT_HOLD_MS = 50L
        const val MIN_HOLD_MS = 1L
        const val MAX_HOLD_MS = 60_000L
        const val MIN_DELAY_MS = 10L
        const val MAX_DELAY_MS = 3_600_000L
    }
}
