package io.github.mohnstollen.timer

import android.app.Application
import io.github.mohnstollen.timer.alarm.Notifier

class TimerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier.createChannels(this)
    }
}
