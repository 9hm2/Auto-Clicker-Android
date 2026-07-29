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
    private fun point(id: Int, delayMs: Long = 100, enabled: Boolean = true, continuousHold: Boolean = false) = ClickPoint(
        id = id,
        xNorm = 0.5f,
        yNorm = 0.5f,
        delayMs = delayMs,
        holdMs = 10,
        enabled = enabled,
        continuousHold = continuousHold,
    )

    private class RecordingClicker : ClickEngine.Clicker {
        val taps = mutableListOf<Int>()
        val holdsStarted = mutableListOf<Int>()
        val holdsStopped = mutableListOf<Int>()

        override suspend fun tap(point: ClickPoint) {
            taps += point.id
        }

        override suspend fun startHold(point: ClickPoint) {
            holdsStarted += point.id
        }

        override suspend fun stopHold(point: ClickPoint) {
            holdsStopped += point.id
        }
    }

    @Test
    fun `does not start with no enabled points`() = runTest {
        val engine = ClickEngine(backgroundScope)
        val clicker = RecordingClicker()
        engine.start(listOf(point(1, enabled = false)), clicker)
        runCurrent()
        assertFalse(engine.isRunning.value)
        assertTrue(clicker.taps.isEmpty())
    }

    @Test
    fun `clicks enabled points in order and loops`() = runTest {
        val engine = ClickEngine(backgroundScope)
        val clicker = RecordingClicker()
        engine.start(listOf(point(1), point(2, enabled = false), point(3)), clicker)
        runCurrent()
        assertTrue(engine.isRunning.value)
        // 1. pont azonnal, a 3. a delay után; 2 teljes ciklus = 4 kattintás
        advanceTimeBy(401)
        engine.stop()
        runCurrent()
        assertEquals(listOf(1, 3, 1, 3, 1), clicker.taps.take(5))
        assertFalse(engine.isRunning.value)
    }

    @Test
    fun `stop is immediate`() = runTest {
        val engine = ClickEngine(backgroundScope)
        val clicker = RecordingClicker()
        engine.start(listOf(point(1, delayMs = 1000)), clicker)
        runCurrent()
        assertEquals(1, clicker.taps.size)
        engine.stop()
        runCurrent()
        assertFalse(engine.isRunning.value)
        advanceTimeBy(5000)
        assertEquals(1, clicker.taps.size)
    }

    @Test
    fun `double start does not spawn second loop`() = runTest {
        val engine = ClickEngine(backgroundScope)
        val clicker = RecordingClicker()
        engine.start(listOf(point(1, delayMs = 100)), clicker)
        runCurrent()
        engine.start(listOf(point(1, delayMs = 100)), clicker)
        runCurrent()
        assertEquals(1, clicker.taps.size)
        engine.stop()
    }

    @Test
    fun `continuous hold points are held for the whole run and released on stop`() = runTest {
        val engine = ClickEngine(backgroundScope)
        val clicker = RecordingClicker()
        engine.start(listOf(point(1, continuousHold = true), point(2)), clicker)
        runCurrent()
        assertEquals(listOf(1), clicker.holdsStarted)
        assertTrue(clicker.holdsStopped.isEmpty())
        // A tartott pont nem tap-el, a másik ciklikusan igen
        advanceTimeBy(301)
        assertTrue(clicker.taps.all { it == 2 })
        assertTrue(clicker.taps.size >= 3)
        engine.stop()
        runCurrent()
        assertEquals(listOf(1), clicker.holdsStopped)
        assertFalse(engine.isRunning.value)
    }

    @Test
    fun `only hold points keeps engine running without taps`() = runTest {
        val engine = ClickEngine(backgroundScope)
        val clicker = RecordingClicker()
        engine.start(listOf(point(1, continuousHold = true)), clicker)
        runCurrent()
        assertTrue(engine.isRunning.value)
        advanceTimeBy(5000)
        assertTrue(clicker.taps.isEmpty())
        assertEquals(listOf(1), clicker.holdsStarted)
        engine.stop()
        runCurrent()
        assertEquals(listOf(1), clicker.holdsStopped)
    }

    @Test
    fun `disabled hold point is not held`() = runTest {
        val engine = ClickEngine(backgroundScope)
        val clicker = RecordingClicker()
        engine.start(listOf(point(1, continuousHold = true, enabled = false), point(2)), clicker)
        runCurrent()
        assertTrue(clicker.holdsStarted.isEmpty())
        engine.stop()
        runCurrent()
        assertTrue(clicker.holdsStopped.isEmpty())
    }
}
