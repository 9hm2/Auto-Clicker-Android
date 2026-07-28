package hu.horvath.autoclicker.engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.TimeSource

/**
 * A kattintási ciklus. A tényleges kattintást a [start]-nak átadott
 * suspend lambda végzi, így az engine Android-függőség nélkül unit tesztelhető.
 */
class ClickEngine(private val scope: CoroutineScope) {
    private var job: Job? = null

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    /** Ha a mért ciklusidő tartósan >20%-kal hosszabb a névlegesnél, ezt hívjuk. */
    var driftListener: ((measuredMs: Long, nominalMs: Long) -> Unit)? = null

    fun start(points: List<ClickPoint>, click: suspend (ClickPoint) -> Unit) {
        if (job?.isActive == true) return
        val active = points.filter { it.enabled }
        if (active.isEmpty()) return
        val nominalCycleMs = active.sumOf { it.delayMs + it.holdMs }
        job = scope.launch {
            _isRunning.value = true
            var slowCycles = 0
            try {
                while (isActive) {
                    val cycleStart = TimeSource.Monotonic.markNow()
                    active.forEach { point ->
                        click(point)
                        delay(point.delayMs)
                    }
                    val measuredMs = cycleStart.elapsedNow().inWholeMilliseconds
                    if (nominalCycleMs > 0 && measuredMs > nominalCycleMs * DRIFT_FACTOR) {
                        slowCycles++
                        if (slowCycles >= DRIFT_CYCLE_THRESHOLD) {
                            driftListener?.invoke(measuredMs, nominalCycleMs)
                            slowCycles = 0
                        }
                    } else {
                        slowCycles = 0
                    }
                }
            } finally {
                _isRunning.value = false
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    private companion object {
        const val DRIFT_FACTOR = 1.2
        const val DRIFT_CYCLE_THRESHOLD = 3
    }
}
