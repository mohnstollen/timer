package io.github.mohnstollen.timer

import io.github.mohnstollen.timer.data.ActiveTimer
import io.github.mohnstollen.timer.data.DayStat
import io.github.mohnstollen.timer.data.Json
import io.github.mohnstollen.timer.data.PomodoroConfig
import io.github.mohnstollen.timer.data.PomodoroPhase
import io.github.mohnstollen.timer.data.Preset
import io.github.mohnstollen.timer.data.Settings
import io.github.mohnstollen.timer.data.TimerKind
import io.github.mohnstollen.timer.data.TimerState
import org.junit.Assert.assertEquals
import org.junit.Test

class JsonTest {
    @Test
    fun presetsRoundTrip() {
        val list = listOf(
            Preset(1, "Tee", 3, "🍵", 0xFF81C784.toInt(), "content://x/1", false),
            Preset(2, "Ohne alles", 10),
        )
        assertEquals(list, Json.presetsFromJson(Json.presetsToJson(list)))
    }

    @Test
    fun timersRoundTrip() {
        val list = listOf(
            ActiveTimer(1, "Tee", TimerKind.DURATION, TimerState.RUNNING, 180_000, 1_700_000_000_000, presetId = 1),
            ActiveTimer(
                2, "Pomodoro", TimerKind.POMODORO, TimerState.DONE, 1_500_000, 1_700_000_100_000,
                ringing = true, pomodoroRound = 3, pomodoroPhase = PomodoroPhase.SHORT_BREAK,
            ),
            ActiveTimer(3, "Bus", TimerKind.UNTIL, TimerState.PAUSED, 60_000, 0, remainingMs = 30_000, targetAt = 5),
        )
        assertEquals(list, Json.timersFromJson(Json.timersToJson(list)))
    }

    @Test
    fun settingsAndStatsRoundTrip() {
        val s = Settings("content://sound", 5, PomodoroConfig(50, 10, 30, 3, false, null, false))
        assertEquals(s, Json.settingsFromJson(Json.settingsToJson(s)))
        assertEquals(Settings(), Json.settingsFromJson("{}"))
        val stats = mapOf("2026-12-04" to DayStat(4, 100))
        assertEquals(stats, Json.statsFromJson(Json.statsToJson(stats)))
    }
}
