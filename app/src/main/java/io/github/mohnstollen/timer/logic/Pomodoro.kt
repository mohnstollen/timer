package io.github.mohnstollen.timer.logic

import io.github.mohnstollen.timer.data.PomodoroConfig
import io.github.mohnstollen.timer.data.PomodoroPhase

data class PomodoroStep(val phase: PomodoroPhase, val round: Int, val minutes: Int)

object Pomodoro {

    fun first(cfg: PomodoroConfig) = PomodoroStep(PomodoroPhase.WORK, 1, cfg.workMin)

    /** Phase nach [phase] in Runde [round]: Arbeit → kurze Pause, jede n-te Runde → lange Pause. */
    fun next(cfg: PomodoroConfig, phase: PomodoroPhase, round: Int): PomodoroStep = when (phase) {
        PomodoroPhase.WORK ->
            if (round % cfg.roundsUntilLong.coerceAtLeast(1) == 0) {
                PomodoroStep(PomodoroPhase.LONG_BREAK, round, cfg.longBreakMin)
            } else {
                PomodoroStep(PomodoroPhase.SHORT_BREAK, round, cfg.shortBreakMin)
            }
        PomodoroPhase.SHORT_BREAK, PomodoroPhase.LONG_BREAK ->
            PomodoroStep(PomodoroPhase.WORK, round + 1, cfg.workMin)
    }

    /** Position im aktuellen Zyklus, z. B. 3 für „Pomodoro 3/4“. */
    fun roundInCycle(cfg: PomodoroConfig, round: Int): Int {
        val n = cfg.roundsUntilLong.coerceAtLeast(1)
        return ((round - 1).coerceAtLeast(0) % n) + 1
    }
}
