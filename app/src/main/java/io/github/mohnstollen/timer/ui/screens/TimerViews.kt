package io.github.mohnstollen.timer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.mohnstollen.timer.R
import io.github.mohnstollen.timer.alarm.Notifier
import io.github.mohnstollen.timer.alarm.TimerEngine
import io.github.mohnstollen.timer.data.ActiveTimer
import io.github.mohnstollen.timer.data.TimerKind
import io.github.mohnstollen.timer.data.TimerState
import io.github.mohnstollen.timer.logic.TimeCalc
import io.github.mohnstollen.timer.ui.ProgressRing
import io.github.mohnstollen.timer.ui.progressAt
import io.github.mohnstollen.timer.ui.remainingAt
import io.github.mohnstollen.timer.ui.timerTitle

/** Kompakte Karte eines laufenden Timers auf dem Startbildschirm. */
@Composable
fun TimerCard(t: ActiveTimer, now: Long, onOpen: () -> Unit) {
    val ctx = LocalContext.current
    val alarm = t.ringing || t.state == TimerState.DONE
    Card(
        colors = if (alarm) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        else CardDefaults.cardColors(),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProgressRing(
                    progress = t.progressAt(now),
                    color = t.color?.let { Color(it) } ?: MaterialTheme.colorScheme.primary,
                    size = 72.dp,
                    stroke = 7.dp,
                ) {
                    Text(t.emoji ?: "⏱️", style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(timerTitle(ctx, t), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        TimeCalc.clock(t.remainingAt(now)),
                        style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                    )
                    Text(subtitle(t), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.padding(top = 8.dp))
            TimerControls(t, compact = true)
        }
    }
}

@Composable
fun subtitle(t: ActiveTimer): String {
    val ctx = LocalContext.current
    return when {
        t.ringing -> Notifier.ringingText(ctx, t)
        t.state == TimerState.PAUSED -> stringResource(R.string.paused)
        t.state == TimerState.DONE -> stringResource(R.string.pomodoro_phase_done)
        t.kind == TimerKind.UNTIL && t.targetAt != null ->
            stringResource(R.string.until_day_time, TimeCalc.dayLabel(t.endAt), TimeCalc.timeOfDay(t.endAt))
        else -> stringResource(R.string.notif_until, TimeCalc.timeOfDay(t.endAt))
    }
}

/** Steuerung: Pause / Fortsetzen / Stopp / +1 min (L2) bzw. Alarm-Buttons. */
@Composable
fun TimerControls(t: ActiveTimer, compact: Boolean) {
    val ctx = LocalContext.current
    val mod = Modifier
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        when {
            t.kind == TimerKind.POMODORO && t.state == TimerState.DONE -> {
                Button(onClick = { TimerEngine.pomodoroNext(ctx, t.id) }, modifier = mod.weight(2f)) {
                    Text(stringResource(R.string.pomodoro_next))
                }
                OutlinedButton(onClick = { TimerEngine.stop(ctx, t.id) }, modifier = mod.weight(1f)) {
                    Text(stringResource(R.string.pomodoro_end), maxLines = 1)
                }
            }
            t.ringing && t.kind == TimerKind.POMODORO -> {
                Button(onClick = { TimerEngine.dismiss(ctx, t.id) }, modifier = mod.weight(2f)) {
                    Text(stringResource(R.string.ok))
                }
                OutlinedButton(onClick = { TimerEngine.stop(ctx, t.id) }, modifier = mod.weight(1f)) {
                    Text(stringResource(R.string.pomodoro_end), maxLines = 1)
                }
            }
            t.ringing || t.state == TimerState.DONE -> {
                Button(onClick = { TimerEngine.dismiss(ctx, t.id) }, modifier = mod.weight(1f)) {
                    Text(stringResource(R.string.stop))
                }
                FilledTonalButton(onClick = { TimerEngine.addMinutes(ctx, t.id, 1) }, modifier = mod.weight(1f)) {
                    Text(stringResource(R.string.plus_1), maxLines = 1)
                }
                FilledTonalButton(onClick = { TimerEngine.addMinutes(ctx, t.id, 5) }, modifier = mod.weight(1f)) {
                    Text(stringResource(R.string.plus_5), maxLines = 1)
                }
            }
            else -> {
                if (t.kind != TimerKind.UNTIL) {
                    if (t.state == TimerState.PAUSED) {
                        Button(onClick = { TimerEngine.resume(ctx, t.id) }, modifier = mod.weight(1f)) {
                            Text(stringResource(R.string.resume), maxLines = 1)
                        }
                    } else {
                        FilledTonalButton(onClick = { TimerEngine.pause(ctx, t.id) }, modifier = mod.weight(1f)) {
                            Text(stringResource(R.string.pause), maxLines = 1)
                        }
                    }
                }
                FilledTonalButton(onClick = { TimerEngine.addMinutes(ctx, t.id, 1) }, modifier = mod.weight(1f)) {
                    Text(stringResource(if (compact) R.string.plus_1 else R.string.plus_1_min), maxLines = 1)
                }
                OutlinedButton(onClick = { TimerEngine.stop(ctx, t.id) }, modifier = mod.weight(1f)) {
                    Text(stringResource(R.string.stop), maxLines = 1)
                }
            }
        }
    }
}
