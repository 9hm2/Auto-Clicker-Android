package hu.horvath.autoclicker.engine

import kotlin.math.roundToInt

/**
 * Normalizált (0..1) és pixel-koordináták közti átváltás.
 * Egy dimenzióra működik; X-re és Y-ra külön hívandó.
 */
object Coords {
    fun toPixel(norm: Float, screenSize: Int): Int {
        if (screenSize <= 0) return 0
        return (norm.coerceIn(0f, 1f) * screenSize).roundToInt().coerceIn(0, screenSize - 1)
    }

    fun toNorm(pixel: Int, screenSize: Int): Float {
        if (screenSize <= 0) return 0f
        return (pixel.toFloat() / screenSize).coerceIn(0f, 1f)
    }
}
