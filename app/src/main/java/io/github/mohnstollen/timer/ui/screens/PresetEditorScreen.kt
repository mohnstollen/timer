package io.github.mohnstollen.timer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.mohnstollen.timer.R
import io.github.mohnstollen.timer.data.Preset
import io.github.mohnstollen.timer.data.Store
import io.github.mohnstollen.timer.ui.DurationWheels
import io.github.mohnstollen.timer.ui.PresetColors
import io.github.mohnstollen.timer.ui.SoundPicker
import io.github.mohnstollen.timer.ui.onColor

/** Preset anlegen/bearbeiten/löschen (P1, P5). [id] == null → neues Preset. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PresetEditorScreen(id: Long?, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val existing = id?.let { pid -> store.presets.value.firstOrNull { it.id == pid } }

    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var h by rememberSaveable { mutableIntStateOf(existing?.minutes?.div(60) ?: 0) }
    var m by rememberSaveable { mutableIntStateOf(existing?.minutes?.rem(60) ?: 5) }
    var emoji by rememberSaveable { mutableStateOf(existing?.emoji ?: "") }
    var color by rememberSaveable { mutableStateOf(existing?.color) }
    var sound by rememberSaveable { mutableStateOf(existing?.soundUri) }
    var vibrate by rememberSaveable { mutableStateOf(existing?.vibrate ?: true) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val total = h * 60 + m
    val valid = name.isNotBlank() && total > 0

    fun save() {
        val p = Preset(
            id = existing?.id ?: store.newPresetId(),
            name = name.trim(),
            minutes = total,
            emoji = emoji.trim().ifBlank { null },
            color = color,
            soundUri = sound,
            vibrate = vibrate,
        )
        store.savePreset(p)
        onBack()
    }

    Scaffold(
        topBar = {
            BackTopBar(
                stringResource(if (existing == null) R.string.new_preset else R.string.edit_preset),
                onBack,
            ) {
                if (existing != null) {
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, stringResource(R.string.delete)) }
                }
                IconButton(onClick = ::save, enabled = valid) { Icon(Icons.Default.Check, stringResource(R.string.save)) }
            }
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = SpacedColumn,
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(40) },
                label = { Text(stringResource(R.string.name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            DurationWheels(
                h, m, { nh, nm -> h = nh; m = nm },
                Modifier.fillMaxWidth(),
                // Ältere Presets mit mehr als 23 h nicht beim Speichern kürzen
                maxHours = maxOf(23, existing?.minutes?.div(60) ?: 0),
            )
            OutlinedTextField(
                value = emoji,
                onValueChange = { emoji = it.take(8) },
                label = { Text(stringResource(R.string.emoji_optional)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(stringResource(R.string.color), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ColorDot(null, color == null) { color = null }
                PresetColors.forEach { c -> ColorDot(c, color == c) { color = c } }
            }
            SoundPicker(sound, { sound = it }, Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.vibration), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(vibrate, { vibrate = it })
            }
            Button(onClick = ::save, enabled = valid, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text(stringResource(R.string.save))
            }
        }
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_preset_q, existing.name)) },
            confirmButton = {
                TextButton(onClick = {
                    store.deletePreset(existing.id)
                    confirmDelete = false
                    onBack()
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun ColorDot(c: Int?, selected: Boolean, onClick: () -> Unit) {
    val fill = c?.let { Color(it) } ?: MaterialTheme.colorScheme.secondaryContainer
    Box(
        Modifier
            .size(40.dp)
            .background(fill, CircleShape)
            .border(
                if (selected) 3.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                CircleShape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Default.Check, null, tint = onColor(fill))
    }
}
