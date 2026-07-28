package hu.horvath.autoclicker.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class CoordsTest {
    @Test
    fun `norm to pixel round trip stays stable`() {
        val width = 1080
        val pixel = 540
        val norm = Coords.toNorm(pixel, width)
        assertEquals(pixel, Coords.toPixel(norm, width))
    }

    @Test
    fun `pixel is clamped into screen`() {
        assertEquals(1079, Coords.toPixel(1f, 1080))
        assertEquals(0, Coords.toPixel(0f, 1080))
        assertEquals(0, Coords.toPixel(-0.5f, 1080))
        assertEquals(1079, Coords.toPixel(1.5f, 1080))
    }

    @Test
    fun `norm is clamped between 0 and 1`() {
        assertEquals(0f, Coords.toNorm(-100, 1080))
        assertEquals(1f, Coords.toNorm(2000, 1080))
    }

    @Test
    fun `zero screen size is safe`() {
        assertEquals(0, Coords.toPixel(0.5f, 0))
        assertEquals(0f, Coords.toNorm(100, 0))
    }

    @Test
    fun `rotation keeps relative position`() {
        // Álló 1080x2400 → fekvő 2400x1080: a normalizált érték nem változik
        val portraitWidth = 1080
        val landscapeWidth = 2400
        val norm = Coords.toNorm(270, portraitWidth)
        assertEquals(0.25f, norm)
        assertEquals(600, Coords.toPixel(norm, landscapeWidth))
    }
}
