@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.mohnstollen.timer.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.mohnstollen.timer.R
import io.github.mohnstollen.timer.data.Preset
import io.github.mohnstollen.timer.data.Store
import io.github.mohnstollen.timer.logic.TimeCalc
import io.github.mohnstollen.timer.ui.theme.TimerTheme

/** Wird beim Platzieren (und ab Android 12 beim Neu-Konfigurieren) des Widgets geöffnet. */
class WidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val widgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Abbrechen = Widget wird nicht platziert
        setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val store = Store.get(this)
        val presets = store.presets.value
        val initial = store.widgetPresets(widgetId) ?: presets.take(4).map { it.id }

        setContent {
            TimerTheme {
                WidgetConfigContent(
                    presets = presets,
                    initial = initial,
                    onCancel = { finish() },
                    onDone = { ids ->
                        store.setWidgetPresets(widgetId, ids)
                        TimerWidgetProvider.render(this, AppWidgetManager.getInstance(this), widgetId)
                        setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                        finish()
                    },
                )
            }
        }
    }
}

@Composable
fun WidgetConfigContent(
    presets: List<Preset>,
    initial: List<Long>,
    onCancel: () -> Unit,
    onDone: (List<Long>) -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf(initial.toLongArray()) }
    fun toggle(id: Long) {
        selected = if (id in selected) selected.filter { it != id }.toLongArray() else selected + id
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.widget_config_title)) },
                actions = { TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) } },
            )
        },
        bottomBar = {
            Button(
                onClick = { onDone(presets.map { it.id }.filter { it in selected }) },
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).height(56.dp),
            ) {
                Text(stringResource(R.string.widget_config_done, selected.count { id -> presets.any { it.id == id } }))
            }
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(vertical = 8.dp),
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            item {
                Text(
                    stringResource(R.string.widget_config_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            items(presets, key = { it.id }) { p ->
                Row(
                    Modifier.fillMaxWidth().clickable { toggle(p.id) }.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = p.id in selected, onCheckedChange = { toggle(p.id) })
                    Spacer(Modifier.width(8.dp))
                    Text(p.emoji ?: "⏱️", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(p.name, style = MaterialTheme.typography.titleMedium)
                        Text(TimeCalc.minutesLabel(p.minutes), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
