package io.github.mohnstollen.timer.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mohnstollen.timer.R
import io.github.mohnstollen.timer.alarm.TimerEngine
import io.github.mohnstollen.timer.data.DayStat
import io.github.mohnstollen.timer.data.PomodoroConfig
import io.github.mohnstollen.timer.data.Store
import io.github.mohnstollen.timer.data.TimerKind
import io.github.mohnstollen.timer.logic.TimeCalc
import io.github.mohnstollen.timer.ui.SoundPicker
import io.github.mohnstollen.timer.ui.rememberNow
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Pomodoro-Modus (PO1–PO4). */
@Composable
fun PomodoroScreen(onBack: () -> Unit, navigate: (String) -> Unit) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val settings by store.settings.collectAsStateWithLifecycle()
    val timers by store.timers.collectAsStateWithLifecycle()
    val stats by store.stats.collectAsStateWithLifecycle()
    val cfg = settings.pomodoro
    val running = timers.filter { it.kind == TimerKind.POMODORO }
    val now = rememberNow()
    fun update(f: (PomodoroConfig) -> PomodoroConfig) = store.updateSettings { it.copy(pomodoro = f(it.pomodoro)) }

    Scaffold(topBar = { BackTopBar(stringResource(R.string.pomodoro), onBack) }) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = SpacedColumn,
        ) {
            if (running.isEmpty()) {
                Button(
                    onClick = { TimerEngine.startPomodoro(ctx) },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) { Text(stringResource(R.string.pomodoro_start)) }
            } else {
                running.forEach { t -> TimerCard(t, now, onOpen = { navigate("timer:${t.id}") }) }
            }

            TodayStats(stats)

            SectionHeader(stringResource(R.string.settings))
            Stepper(stringResource(R.string.pomodoro_work), cfg.workMin, 1..180, " min") { v -> update { it.copy(workMin = v) } }
            Stepper(stringResource(R.string.pomodoro_short), cfg.shortBreakMin, 1..60, " min") { v -> update { it.copy(shortBreakMin = v) } }
            Stepper(stringResource(R.string.pomodoro_long), cfg.longBreakMin, 1..90, " min") { v -> update { it.copy(longBreakMin = v) } }
            Stepper(stringResource(R.string.pomodoro_rounds), cfg.roundsUntilLong, 1..12) { v -> update { it.copy(roundsUntilLong = v) } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.pomodoro_auto), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(if (cfg.autoAdvance) R.string.pomodoro_auto_on else R.string.pomodoro_auto_off),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(cfg.autoAdvance, { v -> update { it.copy(autoAdvance = v) } })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.vibration), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(cfg.vibrate, { v -> update { it.copy(vibrate = v) } })
            }
            SoundPicker(cfg.soundUri, { v -> update { it.copy(soundUri = v) } })
        }
    }
}

@Composable
private fun TodayStats(stats: Map<String, DayStat>) {
    val today = LocalDate.now()
    val todayStat = stats[TimeCalc.dayKey(today)] ?: DayStat()
    val fmt = DateTimeFormatter.ofPattern("EEE, dd.MM.")
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.stats_today), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.stats_line, todayStat.pomodoros, TimeCalc.minutesLabel(todayStat.focusMinutes)),
                style = MaterialTheme.typography.headlineSmall,
            )
            val week = (1..6).map { today.minusDays(it.toLong()) }
                .mapNotNull { d -> stats[TimeCalc.dayKey(d)]?.let { d to it } }
            if (week.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                week.forEach { (d, s) ->
                    Row {
                        Text(d.format(fmt), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            stringResource(R.string.stats_line, s.pomodoros, TimeCalc.minutesLabel(s.focusMinutes)),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}
