package io.github.mohnstollen.timer.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Wird vom AlarmManager ausgelöst, wenn ein Timer abläuft. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val id = intent.getIntExtra(AlarmScheduler.EXTRA_ID, -1)
        if (id >= 0) TimerEngine.onExpired(context, id)
    }

    companion object {
        const val ACTION_FIRE = "io.github.mohnstollen.timer.FIRE"
    }
}

/** Neustart, App-Update, Zeitänderung: Timer wiederherstellen (L6). Die Endzeit ist gespeichert. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            -> TimerEngine.restore(context)
        }
    }
}

/** Buttons in den Benachrichtigungen (L4, A2). */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(AlarmScheduler.EXTRA_ID, -1)
        when (intent.action) {
            ACTION_PAUSE -> TimerEngine.pause(context, id)
            ACTION_RESUME -> TimerEngine.resume(context, id)
            ACTION_ADD1 -> TimerEngine.addMinutes(context, id, 1)
            ACTION_ADD5 -> TimerEngine.addMinutes(context, id, 5)
            ACTION_STOP -> TimerEngine.stop(context, id)
            ACTION_DISMISS -> TimerEngine.dismiss(context, id)
            ACTION_DISMISS_ALL -> TimerEngine.dismissAllRinging(context)
            ACTION_POMODORO_NEXT -> TimerEngine.pomodoroNext(context, id)
        }
    }

    companion object {
        const val ACTION_PAUSE = "io.github.mohnstollen.timer.PAUSE"
        const val ACTION_RESUME = "io.github.mohnstollen.timer.RESUME"
        const val ACTION_ADD1 = "io.github.mohnstollen.timer.ADD1"
        const val ACTION_ADD5 = "io.github.mohnstollen.timer.ADD5"
        const val ACTION_STOP = "io.github.mohnstollen.timer.STOP"
        const val ACTION_DISMISS = "io.github.mohnstollen.timer.DISMISS"
        const val ACTION_DISMISS_ALL = "io.github.mohnstollen.timer.DISMISS_ALL"
        const val ACTION_POMODORO_NEXT = "io.github.mohnstollen.timer.POMODORO_NEXT"
    }
}
