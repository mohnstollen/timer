package io.github.mohnstollen.timer

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mohnstollen.timer.alarm.Notifier
import io.github.mohnstollen.timer.alarm.TimerEngine
import io.github.mohnstollen.timer.data.ActiveTimer
import io.github.mohnstollen.timer.data.Store
import io.github.mohnstollen.timer.data.TimerKind
import io.github.mohnstollen.timer.data.TimerState
import io.github.mohnstollen.timer.ui.theme.TimerTheme

/** Vollbild-Alarm, auch über dem Sperrbildschirm (A2). */
class AlarmActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            TimerTheme {
                val timers by Store.get(this).timers.collectAsStateWithLifecycle()
                val ringing = timers.filter { it.ringing }
                LaunchedEffect(ringing.isEmpty()) {
                    if (ringing.isEmpty()) finish()
                }
                AlarmContent(ringing)
            }
        }
    }
}

@Composable
private fun AlarmContent(ringing: List<ActiveTimer>) {
    val ctx = LocalContext.current
    Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("⏰", style = MaterialTheme.typography.displayLarge)
            Spacer(Modifier.height(16.dp))
            for (t in ringing) {
                Text(
                    Notifier.ringingTitle(ctx, t),
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                )
                Text(
                    Notifier.ringingText(ctx, t),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                if (t.kind == TimerKind.POMODORO) {
                    if (t.state == TimerState.DONE) {
                        Button(onClick = { TimerEngine.pomodoroNext(ctx, t.id) }, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                            Text(stringResource(R.string.pomodoro_next), style = MaterialTheme.typography.titleLarge)
                        }
                    } else {
                        Button(onClick = { TimerEngine.dismiss(ctx, t.id) }, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                            Text(stringResource(R.string.ok), style = MaterialTheme.typography.titleLarge)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { TimerEngine.stop(ctx, t.id) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.pomodoro_end))
                    }
                } else {
                    Button(onClick = { TimerEngine.dismiss(ctx, t.id) }, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                        Text(stringResource(R.string.stop), style = MaterialTheme.typography.titleLarge)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(onClick = { TimerEngine.addMinutes(ctx, t.id, 1) }, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.plus_1_min))
                        }
                        FilledTonalButton(onClick = { TimerEngine.addMinutes(ctx, t.id, 5) }, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.plus_5_min))
                        }
                    }
                }
                Spacer(Modifier.height(32.dp))
            }
            if (ringing.size > 1) {
                OutlinedButton(onClick = { TimerEngine.dismissAllRinging(ctx) }) {
                    Text(stringResource(R.string.stop_all))
                }
            }
        }
    }
}
