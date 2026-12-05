package io.github.mohnstollen.timer.alarm

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import io.github.mohnstollen.timer.R
import io.github.mohnstollen.timer.data.ActiveTimer
import io.github.mohnstollen.timer.data.PomodoroPhase
import io.github.mohnstollen.timer.data.Preset
import io.github.mohnstollen.timer.data.Store
import io.github.mohnstollen.timer.data.TimerKind
import io.github.mohnstollen.timer.data.TimerState
import io.github.mohnstollen.timer.logic.Pomodoro
import io.github.mohnstollen.timer.logic.TimeCalc
import io.github.mohnstollen.timer.widget.TimerWidgetProvider

/**
 * Alle Zustandsänderungen an laufenden Timern laufen hier durch. Nach jeder Änderung gleicht
 * [sync] Alarme, Benachrichtigungen und den Klingel-Service mit dem neuen Zustand ab.
 */
object TimerEngine {

    private const val MIN = 60_000L

    // ---------- Starten ----------

    fun startPreset(ctx: Context, p: Preset) = startDuration(
        ctx, label = p.name, minutes = p.minutes, emoji = p.emoji, color = p.color,
        soundUri = p.soundUri, vibrate = p.vibrate, presetId = p.id,
    )

    fun startDuration(
        ctx: Context,
        label: String,
        minutes: Int,
        emoji: String? = null,
        color: Int? = null,
        soundUri: String? = null,
        vibrate: Boolean = true,
        presetId: Long? = null,
    ) {
        if (minutes <= 0) return
        val store = Store.get(ctx)
        val now = System.currentTimeMillis()
        val t = ActiveTimer(
            id = store.newTimerId(),
            label = label,
            kind = TimerKind.DURATION,
            state = TimerState.RUNNING,
            totalMs = minutes * MIN,
            endAt = now + minutes * MIN,
            emoji = emoji, color = color, soundUri = soundUri, vibrate = vibrate, presetId = presetId,
        )
        mutate(ctx) { it + t }
    }

    fun startUntil(ctx: Context, label: String, targetAt: Long) {
        val store = Store.get(ctx)
        val now = System.currentTimeMillis()
        if (targetAt <= now) return
        val t = ActiveTimer(
            id = store.newTimerId(),
            label = label,
            kind = TimerKind.UNTIL,
            state = TimerState.RUNNING,
            totalMs = targetAt - now,
            endAt = targetAt,
            targetAt = targetAt,
            emoji = "🕘",
        )
        mutate(ctx) { it + t }
    }

    fun startPomodoro(ctx: Context) {
        val store = Store.get(ctx)
        val cfg = store.settings.value.pomodoro
        val step = Pomodoro.first(cfg)
        val now = System.currentTimeMillis()
        val t = ActiveTimer(
            id = store.newTimerId(),
            label = ctx.getString(R.string.pomodoro),
            kind = TimerKind.POMODORO,
            state = TimerState.RUNNING,
            totalMs = step.minutes * MIN,
            endAt = now + step.minutes * MIN,
            emoji = "🍅",
            soundUri = cfg.soundUri,
            vibrate = cfg.vibrate,
            pomodoroRound = step.round,
            pomodoroPhase = step.phase,
        )
        mutate(ctx) { it + t }
    }

    // ---------- Steuerung ----------

    fun pause(ctx: Context, id: Int) = modify(ctx, id) { t ->
        if (t.state != TimerState.RUNNING) t
        else t.copy(state = TimerState.PAUSED, remainingMs = (t.endAt - System.currentTimeMillis()).coerceAtLeast(1000))
    }

    fun resume(ctx: Context, id: Int) = modify(ctx, id) { t ->
        if (t.state != TimerState.PAUSED) t
        else t.copy(state = TimerState.RUNNING, endAt = System.currentTimeMillis() + t.remainingMs)
    }

    /** +X min: bei laufenden/pausierten Timern verlängern, bei abgelaufenen neu starten (Snooze). */
    fun addMinutes(ctx: Context, id: Int, minutes: Int) = modify(ctx, id) { t ->
        val add = minutes * MIN
        when (t.state) {
            TimerState.RUNNING -> t.copy(endAt = t.endAt + add, totalMs = t.totalMs + add, ringing = false)
            TimerState.PAUSED -> t.copy(remainingMs = t.remainingMs + add, totalMs = t.totalMs + add)
            TimerState.DONE -> t.copy(
                state = TimerState.RUNNING,
                endAt = System.currentTimeMillis() + add,
                totalMs = add,
                ringing = false,
            )
        }
    }

    fun stop(ctx: Context, id: Int) = mutate(ctx) { list -> list.filterNot { it.id == id } }

    /** „Stopp“ am klingelnden Alarm. Normale Timer verschwinden, Pomodoro läuft weiter bzw. wartet. */
    fun dismiss(ctx: Context, id: Int) = mutate(ctx) { list ->
        list.mapNotNull { t ->
            when {
                t.id != id -> t
                t.kind == TimerKind.POMODORO -> t.copy(ringing = false)
                t.state == TimerState.DONE -> null
                else -> t.copy(ringing = false)
            }
        }
    }

    fun dismissAllRinging(ctx: Context) {
        Store.get(ctx).timers.value.filter { it.ringing }.forEach { dismiss(ctx, it.id) }
    }

    /** Pomodoro (Bestätigungs-Modus): nächste Phase starten. */
    fun pomodoroNext(ctx: Context, id: Int) {
        val cfg = Store.get(ctx).settings.value.pomodoro
        modify(ctx, id) { t ->
            if (t.kind != TimerKind.POMODORO || t.state != TimerState.DONE) t
            else {
                val step = Pomodoro.next(cfg, t.pomodoroPhase ?: PomodoroPhase.WORK, t.pomodoroRound)
                t.copy(
                    state = TimerState.RUNNING,
                    ringing = false,
                    totalMs = step.minutes * MIN,
                    endAt = System.currentTimeMillis() + step.minutes * MIN,
                    pomodoroPhase = step.phase,
                    pomodoroRound = step.round,
                )
            }
        }
    }

    // ---------- Ablauf ----------

    /** Vom AlarmManager aufgerufen (oder beim Wiederherstellen, wenn ein Ablauf verpasst wurde). */
    fun onExpired(ctx: Context, id: Int) {
        val store = Store.get(ctx)
        val now = System.currentTimeMillis()
        val cfg = store.settings.value.pomodoro
        var focusDone: Int? = null
        mutate(ctx) { list ->
            list.map { t ->
                if (t.id != id || t.state != TimerState.RUNNING) return@map t
                if (t.endAt > now + 2_000) return@map t // zu früh/alt – wird über sync neu geplant
                if (t.kind != TimerKind.POMODORO) {
                    return@map t.copy(state = TimerState.DONE, ringing = true)
                }
                if (t.pomodoroPhase == PomodoroPhase.WORK) focusDone = (t.totalMs / MIN).toInt()
                if (cfg.autoAdvance) {
                    val step = Pomodoro.next(cfg, t.pomodoroPhase ?: PomodoroPhase.WORK, t.pomodoroRound)
                    t.copy(
                        state = TimerState.RUNNING,
                        ringing = true,
                        totalMs = step.minutes * MIN,
                        endAt = now + step.minutes * MIN,
                        pomodoroPhase = step.phase,
                        pomodoroRound = step.round,
                    )
                } else {
                    t.copy(state = TimerState.DONE, ringing = true)
                }
            }
        }
        focusDone?.let { store.addPomodoro(TimeCalc.dayKey(now), it) }
    }

    /** Nach Neustart, App-Update oder App-Start: verpasste Abläufe nachholen und alles neu planen. */
    fun restore(ctx: Context) {
        val now = System.currentTimeMillis()
        Store.get(ctx).timers.value
            .filter { it.state == TimerState.RUNNING && it.endAt <= now }
            .forEach { onExpired(ctx, it.id) }
        val list = Store.get(ctx).timers.value
        sync(ctx, emptyList(), list, force = true)
    }

    /** Klingeln nach X Minuten automatisch beenden (A3). */
    fun autoStop(ctx: Context) {
        val ringing = Store.get(ctx).timers.value.filter { it.ringing }
        ringing.forEach { t ->
            if (t.kind != TimerKind.POMODORO) Notifier.showMissed(ctx, t)
            dismiss(ctx, t.id)
        }
    }

    // ---------- intern ----------

    private fun modify(ctx: Context, id: Int, f: (ActiveTimer) -> ActiveTimer) =
        mutate(ctx) { list -> list.map { if (it.id == id) f(it) else it } }

    private fun mutate(ctx: Context, f: (List<ActiveTimer>) -> List<ActiveTimer>) {
        val (old, new) = Store.get(ctx).updateTimers(f)
        sync(ctx, old, new)
    }

    private fun sync(ctx: Context, old: List<ActiveTimer>, new: List<ActiveTimer>, force: Boolean = false) {
        val app = ctx.applicationContext
        val oldById = old.associateBy { it.id }
        val newById = new.associateBy { it.id }

        // Alarme
        for (o in old) {
            val n = newById[o.id]
            if (o.state == TimerState.RUNNING && (n == null || n.state != TimerState.RUNNING)) {
                AlarmScheduler.cancel(app, o.id)
            }
        }
        for (n in new) {
            if (n.state == TimerState.RUNNING && (force || oldById[n.id] != n)) {
                AlarmScheduler.schedule(app, n)
            }
        }

        // Benachrichtigungen pro Timer
        for (o in old) if (o.id !in newById) Notifier.cancelTimer(app, o.id)
        for (n in new) if (force || oldById[n.id] != n) Notifier.showTimer(app, n)

        // Widgets (Restzeit zählt der Chronometer im Widget selbst herunter)
        if (force || old != new) TimerWidgetProvider.updateAll(app)

        // Klingeln
        val ringingNow = new.any { it.ringing }
        val ringingBefore = old.any { it.ringing }
        if (ringingNow && (force || new.filter { it.ringing } != old.filter { it.ringing })) {
            try {
                ContextCompat.startForegroundService(app, Intent(app, AlarmService::class.java))
            } catch (e: Exception) {
                // Start aus dem Hintergrund nicht erlaubt – dann zumindest laute Benachrichtigung.
                Log.e("TimerEngine", "AlarmService konnte nicht starten", e)
                Notifier.showRingingFallback(app, new.filter { it.ringing })
            }
        } else if (!ringingNow && (ringingBefore || force)) {
            app.stopService(Intent(app, AlarmService::class.java))
            Notifier.cancelRinging(app)
        }
    }
}
