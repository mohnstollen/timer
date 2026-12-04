package io.github.mohnstollen.timer

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import io.github.mohnstollen.timer.alarm.AlarmService
import io.github.mohnstollen.timer.alarm.TimerEngine
import io.github.mohnstollen.timer.data.PomodoroPhase
import io.github.mohnstollen.timer.data.Store
import io.github.mohnstollen.timer.data.TimerKind
import io.github.mohnstollen.timer.data.TimerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TimerEngineTest {

    private lateinit var app: Application
    private val store get() = Store.get(app)
    private val alarms get() = shadowOf(app.getSystemService(AlarmManager::class.java))
    private val notifications get() = shadowOf(app.getSystemService(NotificationManager::class.java))

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("timer_state", 0).edit().clear().commit()
        Store.resetForTest()
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
    }

    private fun startedService(): Intent? = shadowOf(app).nextStartedService

    @Test
    fun defaultPresetsAreSeeded() {
        assertEquals(listOf("Tee", "10 Minuten", "Pomodoro"), store.presets.value.map { it.name })
        assertEquals(listOf(3, 10, 25), store.presets.value.map { it.minutes })
    }

    @Test
    fun startingPresetSchedulesExactAlarmAndNotification() {
        val before = System.currentTimeMillis()
        TimerEngine.startPreset(app, store.presets.value.first())
        val t = store.timers.value.single()
        assertEquals(TimerState.RUNNING, t.state)
        assertTrue(t.endAt in before + 180_000..System.currentTimeMillis() + 180_000)

        val alarm = alarms.nextScheduledAlarm
        assertNotNull(alarm)
        assertEquals(t.endAt, alarm!!.triggerAtTime)
        assertNotNull("setAlarmClock verwendet", alarm.alarmClockInfo)
        assertEquals(1, notifications.allNotifications.size)
    }

    @Test
    fun multipleTimersRunInParallel() {
        TimerEngine.startPreset(app, store.presets.value[0])
        TimerEngine.startPreset(app, store.presets.value[2])
        TimerEngine.startUntil(app, "Bus", System.currentTimeMillis() + 3_600_000)
        assertEquals(3, store.timers.value.size)
        assertEquals(3, alarms.scheduledAlarms.size)
        assertEquals(3, notifications.allNotifications.size)
    }

    @Test
    fun pauseResumeAndAddMinute() {
        TimerEngine.startDuration(app, "X", 10)
        val id = store.timers.value.single().id
        TimerEngine.pause(app, id)
        val paused = store.timers.value.single()
        assertEquals(TimerState.PAUSED, paused.state)
        assertTrue(paused.remainingMs in 590_000..600_000)
        assertTrue("Alarm beim Pausieren entfernt", alarms.scheduledAlarms.isEmpty())

        TimerEngine.addMinutes(app, id, 1)
        assertTrue(store.timers.value.single().remainingMs in 650_000..660_000)

        TimerEngine.resume(app, id)
        assertEquals(TimerState.RUNNING, store.timers.value.single().state)
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test
    fun expiryRingsAndStopRemovesTimer() {
        TimerEngine.startDuration(app, "Tee", 3)
        val t = store.timers.value.single()
        forceExpire(t.id)
        TimerEngine.onExpired(app, t.id)

        val rung = store.timers.value.single()
        assertEquals(TimerState.DONE, rung.state)
        assertTrue(rung.ringing)
        assertEquals(AlarmService::class.java.name, startedService()?.component?.className)

        TimerEngine.dismiss(app, t.id)
        assertTrue(store.timers.value.isEmpty())
        assertTrue(notifications.allNotifications.isEmpty())
    }

    @Test
    fun earlyAlarmIsIgnored() {
        TimerEngine.startDuration(app, "Tee", 3)
        val t = store.timers.value.single()
        TimerEngine.onExpired(app, t.id)
        assertEquals(TimerState.RUNNING, store.timers.value.single().state)
    }

    @Test
    fun snoozeRestartsWithOneMinute() {
        TimerEngine.startDuration(app, "Tee", 3)
        val id = store.timers.value.single().id
        forceExpire(id)
        TimerEngine.onExpired(app, id)
        TimerEngine.addMinutes(app, id, 1)
        val t = store.timers.value.single()
        assertEquals(TimerState.RUNNING, t.state)
        assertEquals(false, t.ringing)
        assertEquals(60_000, t.totalMs)
    }

    @Test
    fun pomodoroAutoAdvancesAndCountsStats() {
        TimerEngine.startPomodoro(app)
        val id = store.timers.value.single().id
        forceExpire(id)
        TimerEngine.onExpired(app, id)

        val t = store.timers.value.single()
        assertEquals(TimerKind.POMODORO, t.kind)
        assertEquals(TimerState.RUNNING, t.state)
        assertEquals(PomodoroPhase.SHORT_BREAK, t.pomodoroPhase)
        assertTrue(t.ringing)
        assertEquals(1, store.stats.value.values.single().pomodoros)
        assertEquals(25, store.stats.value.values.single().focusMinutes)

        TimerEngine.dismiss(app, id)
        assertEquals(false, store.timers.value.single().ringing)
        assertEquals(TimerState.RUNNING, store.timers.value.single().state)
    }

    @Test
    fun pomodoroWaitsForConfirmation() {
        store.updateSettings { it.copy(pomodoro = it.pomodoro.copy(autoAdvance = false)) }
        TimerEngine.startPomodoro(app)
        val id = store.timers.value.single().id
        forceExpire(id)
        TimerEngine.onExpired(app, id)
        assertEquals(TimerState.DONE, store.timers.value.single().state)

        TimerEngine.dismiss(app, id) // Ton aus, wartet weiter
        assertEquals(TimerState.DONE, store.timers.value.single().state)

        TimerEngine.pomodoroNext(app, id)
        val t = store.timers.value.single()
        assertEquals(TimerState.RUNNING, t.state)
        assertEquals(PomodoroPhase.SHORT_BREAK, t.pomodoroPhase)
        assertEquals(5 * 60_000L, t.totalMs)
    }

    @Test
    fun restoreAfterRebootReschedulesAndCatchesUpMissed() {
        TimerEngine.startDuration(app, "Lang", 60)
        TimerEngine.startDuration(app, "Kurz", 1)
        val kurz = store.timers.value.first { it.label == "Kurz" }.id
        forceExpire(kurz)

        // "Neustart": Prozess weg, Alarme weg, nur gespeicherter Zustand bleibt
        Store.resetForTest()
        alarms.scheduledAlarms.toList().forEach { app.getSystemService(AlarmManager::class.java).cancel(it.operation!!) }
        assertTrue(alarms.scheduledAlarms.isEmpty())

        TimerEngine.restore(app)
        val timers = store.timers.value
        assertEquals(TimerState.RUNNING, timers.first { it.label == "Lang" }.state)
        assertTrue(timers.first { it.label == "Kurz" }.ringing)
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test
    fun untilTimerUsesTargetAsEnd() {
        val target = System.currentTimeMillis() + 18 * 60_000
        TimerEngine.startUntil(app, "bis 09:00", target)
        val t = store.timers.value.single()
        assertEquals(target, t.endAt)
        assertEquals(target, t.targetAt)
        assertNull(t.pomodoroPhase)
    }

    /** Setzt die Endzeit eines laufenden Timers in die Vergangenheit (wie nach Ablauf). */
    private fun forceExpire(id: Int) {
        store.updateTimers { list -> list.map { if (it.id == id) it.copy(endAt = System.currentTimeMillis() - 1) else it } }
    }
}
