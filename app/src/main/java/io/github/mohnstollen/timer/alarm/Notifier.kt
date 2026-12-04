package io.github.mohnstollen.timer.alarm

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.mohnstollen.timer.AlarmActivity
import io.github.mohnstollen.timer.MainActivity
import io.github.mohnstollen.timer.R
import io.github.mohnstollen.timer.data.ActiveTimer
import io.github.mohnstollen.timer.data.TimerKind
import io.github.mohnstollen.timer.data.TimerState
import io.github.mohnstollen.timer.logic.TimeCalc
import io.github.mohnstollen.timer.ui.timerTitle

object Notifier {

    const val CH_RUNNING = "running"
    const val CH_ALARM = "alarm"
    const val CH_INFO = "info"

    const val ID_RINGING = 1
    private const val ID_TIMER_BASE = 10_000
    private const val ID_MISSED_BASE = 2_000_000

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_RUNNING, ctx.getString(R.string.channel_running), NotificationManager.IMPORTANCE_LOW).apply {
                description = ctx.getString(R.string.channel_running_desc)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_ALARM, ctx.getString(R.string.channel_alarm), NotificationManager.IMPORTANCE_HIGH).apply {
                description = ctx.getString(R.string.channel_alarm_desc)
                // Ton und Vibration spielt der AlarmService selbst über den Alarm-Kanal.
                setSound(null, null)
                enableVibration(false)
                setBypassDnd(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_INFO, ctx.getString(R.string.channel_info), NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    private fun canPost(ctx: Context) =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED ||
            android.os.Build.VERSION.SDK_INT < 33

    private fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 0,
        Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun action(ctx: Context, action: String, id: Int, code: Int): PendingIntent = PendingIntent.getBroadcast(
        ctx, id * 16 + code,
        Intent(ctx, ActionReceiver::class.java).setAction(action).putExtra(AlarmScheduler.EXTRA_ID, id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Laufende/pausierte Timer: dauerhafte Benachrichtigung mit Countdown und Buttons (L4). */
    fun showTimer(ctx: Context, t: ActiveTimer) {
        if (!canPost(ctx)) return
        val nm = NotificationManagerCompat.from(ctx)
        val title = timerTitle(ctx, t)
        val b = NotificationCompat.Builder(ctx, CH_RUNNING)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle(title)
            .setContentIntent(openApp(ctx))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setGroup("timers")
            .setSortKey("%012d".format(t.endAt))
        t.color?.let { b.setColor(it) }

        when (t.state) {
            TimerState.RUNNING -> {
                b.setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .setWhen(t.endAt)
                    .setShowWhen(true)
                    .setContentText(ctx.getString(R.string.notif_until, TimeCalc.timeOfDay(t.endAt)))
                if (t.kind != TimerKind.UNTIL) {
                    b.addAction(0, ctx.getString(R.string.pause), action(ctx, ActionReceiver.ACTION_PAUSE, t.id, 1))
                }
                b.addAction(0, ctx.getString(R.string.plus_1_min), action(ctx, ActionReceiver.ACTION_ADD1, t.id, 2))
                b.addAction(0, ctx.getString(R.string.stop), action(ctx, ActionReceiver.ACTION_STOP, t.id, 3))
            }
            TimerState.PAUSED -> {
                b.setShowWhen(false)
                    .setContentText(ctx.getString(R.string.notif_paused, TimeCalc.clock(t.remainingMs)))
                    .addAction(0, ctx.getString(R.string.resume), action(ctx, ActionReceiver.ACTION_RESUME, t.id, 4))
                    .addAction(0, ctx.getString(R.string.plus_1_min), action(ctx, ActionReceiver.ACTION_ADD1, t.id, 2))
                    .addAction(0, ctx.getString(R.string.stop), action(ctx, ActionReceiver.ACTION_STOP, t.id, 3))
            }
            TimerState.DONE -> {
                if (t.ringing || t.kind != TimerKind.POMODORO) {
                    nm.cancel(ID_TIMER_BASE + t.id)
                    return
                }
                // Pomodoro wartet auf Bestätigung der nächsten Phase.
                b.setShowWhen(false)
                    .setContentText(ctx.getString(R.string.pomodoro_phase_done))
                    .addAction(0, ctx.getString(R.string.pomodoro_next), action(ctx, ActionReceiver.ACTION_POMODORO_NEXT, t.id, 5))
                    .addAction(0, ctx.getString(R.string.pomodoro_end), action(ctx, ActionReceiver.ACTION_STOP, t.id, 3))
            }
        }
        try {
            nm.notify(ID_TIMER_BASE + t.id, b.build())
        } catch (_: SecurityException) {
        }
    }

    fun cancelTimer(ctx: Context, id: Int) = NotificationManagerCompat.from(ctx).cancel(ID_TIMER_BASE + id)

    /** Klingel-Benachrichtigung mit Vollbild-Intent für den Sperrbildschirm (A2). */
    fun buildRinging(ctx: Context, ringing: List<ActiveTimer>): Notification {
        val fullScreen = PendingIntent.getActivity(
            ctx, 1,
            Intent(ctx, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val b = NotificationCompat.Builder(ctx, CH_ALARM)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreen)
            .setFullScreenIntent(fullScreen, true)

        val single = ringing.singleOrNull()
        if (single != null) {
            b.setContentTitle(ringingTitle(ctx, single))
                .setContentText(ringingText(ctx, single))
            if (single.kind == TimerKind.POMODORO) {
                if (single.state == TimerState.DONE) {
                    b.addAction(0, ctx.getString(R.string.pomodoro_next), action(ctx, ActionReceiver.ACTION_POMODORO_NEXT, single.id, 5))
                } else {
                    b.addAction(0, ctx.getString(R.string.ok), action(ctx, ActionReceiver.ACTION_DISMISS, single.id, 6))
                }
                b.addAction(0, ctx.getString(R.string.pomodoro_end), action(ctx, ActionReceiver.ACTION_STOP, single.id, 3))
            } else {
                b.addAction(0, ctx.getString(R.string.stop), action(ctx, ActionReceiver.ACTION_DISMISS, single.id, 6))
                    .addAction(0, ctx.getString(R.string.plus_1_min), action(ctx, ActionReceiver.ACTION_ADD1, single.id, 2))
                    .addAction(0, ctx.getString(R.string.plus_5_min), action(ctx, ActionReceiver.ACTION_ADD5, single.id, 7))
            }
        } else {
            b.setContentTitle(ctx.getString(R.string.n_timers_done, ringing.size))
                .setContentText(ringing.joinToString(" · ") { timerTitle(ctx, it) })
                .addAction(
                    0, ctx.getString(R.string.stop_all),
                    PendingIntent.getBroadcast(
                        ctx, 3,
                        Intent(ctx, ActionReceiver::class.java).setAction(ActionReceiver.ACTION_DISMISS_ALL),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    ),
                )
        }
        return b.build()
    }

    fun ringingTitle(ctx: Context, t: ActiveTimer): String =
        if (t.kind == TimerKind.POMODORO) ctx.getString(R.string.pomodoro_phase_over)
        else ctx.getString(R.string.timer_done, timerTitle(ctx, t))

    fun ringingText(ctx: Context, t: ActiveTimer): String = when {
        t.kind == TimerKind.POMODORO && t.state == TimerState.RUNNING ->
            ctx.getString(R.string.pomodoro_now, timerTitle(ctx, t))
        t.kind == TimerKind.POMODORO -> ctx.getString(R.string.pomodoro_phase_done)
        else -> ctx.getString(R.string.expired_at, TimeCalc.timeOfDay(t.endAt))
    }

    /** Falls der Service nicht starten darf: wenigstens die Klingel-Benachrichtigung zeigen. */
    fun showRingingFallback(ctx: Context, ringing: List<ActiveTimer>) {
        if (!canPost(ctx) || ringing.isEmpty()) return
        try {
            NotificationManagerCompat.from(ctx).notify(ID_RINGING, buildRinging(ctx, ringing))
        } catch (_: SecurityException) {
        }
    }

    fun cancelRinging(ctx: Context) = NotificationManagerCompat.from(ctx).cancel(ID_RINGING)

    /** Klingeln wurde nach X Minuten automatisch beendet. */
    fun showMissed(ctx: Context, t: ActiveTimer) {
        if (!canPost(ctx)) return
        val n = NotificationCompat.Builder(ctx, CH_INFO)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle(ctx.getString(R.string.timer_done, timerTitle(ctx, t)))
            .setContentText(ctx.getString(R.string.missed_text, TimeCalc.timeOfDay(t.endAt)))
            .setContentIntent(openApp(ctx))
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(ID_MISSED_BASE + t.id, n)
        } catch (_: SecurityException) {
        }
    }
}
