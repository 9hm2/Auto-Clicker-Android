package hu.horvath.autoclicker.engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.TimeSource

/**
 * A kattintási ciklus. A tényleges gesztusokat a [Clicker] végzi, így az
 * engine Android-függőség nélkül unit tesztelhető.
 *
 * A [ClickPoint.continuousHold] pontok a futás elején lenyomódnak és a
 * leállításig nyomva maradnak; a többi pont a szokásos ciklusban kattint.
 */
class ClickEngine(private val scope: CoroutineScope) {

    interface Clicker {
        suspend fun tap(point: ClickPoint)

        suspend fun startHold(point: ClickPoint)

        suspend fun stopHold(point: ClickPoint)
    }

    private var job: Job? = null

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    /** Ha a mért ciklusidő tartósan >20%-kal hosszabb a névlegesnél, ezt hívjuk. */
    var driftListener: ((measuredMs: Long, nominalMs: Long) -> Unit)? = null

    fun start(points: List<ClickPoint>, clicker: Clicker) {
        if (job?.isActive == true) return
        val active = points.filter { it.enabled }
        if (active.isEmpty()) return
        val holdPoints = active.filter { it.continuousHold }
        val tapPoints = active.filterNot { it.continuousHold }
        val nominalCycleMs = tapPoints.sumOf { it.delayMs + it.holdMs }
        job = scope.launch {
            _isRunning.value = true
            var slowCycles = 0
            try {
                holdPoints.forEach { clicker.startHold(it) }
                while (isActive) {
                    if (tapPoints.isEmpty()) {
                        // Csak tartott pontok vannak — a ciklusnak nincs dolga
                        delay(IDLE_POLL_MS)
                        continue
                    }
                    val cycleStart = TimeSource.Monotonic.markNow()
                    tapPoints.forEach { point ->
                        clicker.tap(point)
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
                withContext(NonCancellable) {
                    holdPoints.forEach { runCatching { clicker.stopHold(it) } }
                }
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
        const val IDLE_POLL_MS = 1_000L
    }
}
