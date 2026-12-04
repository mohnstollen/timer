package io.github.mohnstollen.timer.ui

import android.content.Context
import io.github.mohnstollen.timer.R
import io.github.mohnstollen.timer.data.ActiveTimer
import io.github.mohnstollen.timer.data.PomodoroPhase
import io.github.mohnstollen.timer.data.Store
import io.github.mohnstollen.timer.data.TimerKind
import io.github.mohnstollen.timer.data.TimerState
import io.github.mohnstollen.timer.logic.Pomodoro

fun phaseName(ctx: Context, phase: PomodoroPhase?): String = when (phase) {
    PomodoroPhase.SHORT_BREAK -> ctx.getString(R.string.phase_short_break)
    PomodoroPhase.LONG_BREAK -> ctx.getString(R.string.phase_long_break)
    else -> ctx.getString(R.string.phase_work)
}

/** Anzeigename eines laufenden Timers, z. B. „🍵 Tee“ oder „🍅 Pomodoro 3/4 · Arbeit“. */
fun timerTitle(ctx: Context, t: ActiveTimer): String {
    val base = if (t.kind == TimerKind.POMODORO) {
        val cfg = Store.get(ctx).settings.value.pomodoro
        ctx.getString(
            R.string.pomodoro_title,
            Pomodoro.roundInCycle(cfg, t.pomodoroRound),
            cfg.roundsUntilLong,
            phaseName(ctx, t.pomodoroPhase),
        )
    } else {
        t.label
    }
    return listOfNotNull(t.emoji?.takeIf { it.isNotBlank() }, base).joinToString(" ")
}

/** Restzeit in ms zum Zeitpunkt [now]. */
fun ActiveTimer.remainingAt(now: Long): Long = when (state) {
    TimerState.RUNNING -> (endAt - now).coerceAtLeast(0)
    TimerState.PAUSED -> remainingMs
    TimerState.DONE -> 0
}

/** Fortschritt 0..1 (1 = abgelaufen). */
fun ActiveTimer.progressAt(now: Long): Float =
    if (totalMs <= 0) 1f else (1f - remainingAt(now).toFloat() / totalMs).coerceIn(0f, 1f)
