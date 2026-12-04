package io.github.mohnstollen.timer

import io.github.mohnstollen.timer.data.PomodoroConfig
import io.github.mohnstollen.timer.data.PomodoroPhase.LONG_BREAK
import io.github.mohnstollen.timer.data.PomodoroPhase.SHORT_BREAK
import io.github.mohnstollen.timer.data.PomodoroPhase.WORK
import io.github.mohnstollen.timer.logic.Pomodoro
import org.junit.Assert.assertEquals
import org.junit.Test

class PomodoroTest {
    private val cfg = PomodoroConfig(workMin = 25, shortBreakMin = 5, longBreakMin = 20, roundsUntilLong = 4)

    @Test
    fun fullCycle() {
        var step = Pomodoro.first(cfg)
        val seen = mutableListOf(step.phase to step.minutes)
        repeat(8) {
            step = Pomodoro.next(cfg, step.phase, step.round)
            seen += step.phase to step.minutes
        }
        assertEquals(
            listOf(
                WORK to 25, SHORT_BREAK to 5, WORK to 25, SHORT_BREAK to 5,
                WORK to 25, SHORT_BREAK to 5, WORK to 25, LONG_BREAK to 20, WORK to 25,
            ),
            seen,
        )
        assertEquals(5, step.round)
        assertEquals(1, Pomodoro.roundInCycle(cfg, step.round))
    }

    @Test
    fun roundInCycle() {
        assertEquals(3, Pomodoro.roundInCycle(cfg, 3))
        assertEquals(4, Pomodoro.roundInCycle(cfg, 8))
        assertEquals(2, Pomodoro.roundInCycle(cfg, 10))
    }
}
