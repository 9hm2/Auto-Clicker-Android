package hu.horvath.autoclicker.engine

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ClickEngineTest {
    private fun point(id: Int, delayMs: Long = 100, enabled: Boolean = true) =
        ClickPoint(id = id, xNorm = 0.5f, yNorm = 0.5f, delayMs = delayMs, holdMs = 10, enabled = enabled)

    @Test
    fun `does not start with no enabled points`() = runTest {
        val engine = ClickEngine(backgroundScope)
        engine.start(listOf(point(1, enabled = false))) { }
        runCurrent()
        assertFalse(engine.isRunning.value)
    }

    @Test
    fun `clicks enabled points in order and loops`() = runTest {
        val engine = ClickEngine(backgroundScope)
        val clicked = mutableListOf<Int>()
        engine.start(listOf(point(1), point(2, enabled = false), point(3))) { clicked += it.id }
        runCurrent()
        assertTrue(engine.isRunning.value)
        // 1. pont azonnal, a 3. a delay után; 2 teljes ciklus = 4 kattintás
        advanceTimeBy(401)
        engine.stop()
        runCurrent()
        assertEquals(listOf(1, 3, 1, 3, 1), clicked.take(5))
        assertFalse(engine.isRunning.value)
    }

    @Test
    fun `stop is immediate`() = runTest {
        val engine = ClickEngine(backgroundScope)
        var count = 0
        engine.start(listOf(point(1, delayMs = 1000))) { count++ }
        runCurrent()
        assertEquals(1, count)
        engine.stop()
        runCurrent()
        assertFalse(engine.isRunning.value)
        advanceTimeBy(5000)
        assertEquals(1, count)
    }

    @Test
    fun `double start does not spawn second loop`() = runTest {
        val engine = ClickEngine(backgroundScope)
        var count = 0
        engine.start(listOf(point(1, delayMs = 100))) { count++ }
        runCurrent()
        engine.start(listOf(point(1, delayMs = 100))) { count++ }
        runCurrent()
        assertEquals(1, count)
        engine.stop()
    }
}
