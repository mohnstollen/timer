@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.mohnstollen.timer.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.mohnstollen.timer.R
import io.github.mohnstollen.timer.alarm.TimerEngine
import io.github.mohnstollen.timer.logic.TimeCalc
import io.github.mohnstollen.timer.ui.rememberNow
import java.time.LocalTime

/** Countdown bis zu einer Uhrzeit (U1–U4). */
@Composable
fun UntilTimeScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val initial = remember {
        // Vorschlag: in ca. 30 min, auf 5 min gerundet
        val t = LocalTime.now().plusMinutes(30)
        t.withMinute(t.minute / 5 * 5)
    }
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
    var name by rememberSaveable { mutableStateOf("") }
    val now = rememberNow(1000)
    val target = TimeCalc.until(now, state.hour, state.minute)
    val hhmm = "%02d:%02d".format(state.hour, state.minute)

    Scaffold(topBar = { BackTopBar(stringResource(R.string.until_time), onBack) }) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TimePicker(state)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    // U2: Restzeit und Zielzeit vor dem Start
                    Text(
                        stringResource(R.string.until_preview, TimeCalc.roughDuration(target.remainingMs), hhmm),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            }
            if (target.tomorrow) {
                // U3: Uhrzeit heute schon vorbei → morgen, deutlich anzeigen
                Spacer(Modifier.height(8.dp))
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, null)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            stringResource(R.string.until_tomorrow_hint, hhmm, TimeCalc.dayLabel(target.targetAt)),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(40) },
                label = { Text(stringResource(R.string.name_optional_until)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    val t = TimeCalc.until(System.currentTimeMillis(), state.hour, state.minute)
                    TimerEngine.startUntil(ctx, name.ifBlank { ctx.getString(R.string.until_label, hhmm) }, t.targetAt)
                    onBack()
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text(stringResource(R.string.start)) }
        }
    }
}
