package io.github.mohnstollen.timer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mohnstollen.timer.data.Store
import io.github.mohnstollen.timer.logic.TimeCalc
import io.github.mohnstollen.timer.ui.ProgressRing
import io.github.mohnstollen.timer.ui.progressAt
import io.github.mohnstollen.timer.ui.rememberNow
import io.github.mohnstollen.timer.ui.remainingAt
import io.github.mohnstollen.timer.ui.timerTitle

/** Große Restzeit-Anzeige mit Fortschrittsring (L3). */
@Composable
fun TimerDetailScreen(id: Int, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val timers by Store.get(ctx).timers.collectAsStateWithLifecycle()
    val t = timers.firstOrNull { it.id == id }
    LaunchedEffect(t == null) { if (t == null) onBack() }
    if (t == null) return
    val now = rememberNow(200)

    Scaffold(topBar = { BackTopBar(timerTitle(ctx, t), onBack) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            ProgressRing(
                progress = t.progressAt(now),
                size = 280.dp,
                stroke = 14.dp,
                color = t.color?.let { Color(it) } ?: MaterialTheme.colorScheme.primary,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(t.emoji ?: "⏱️", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        TimeCalc.clock(t.remainingAt(now)),
                        style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(subtitle(t), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(32.dp))
            TimerControls(t, compact = false)
        }
    }
}
