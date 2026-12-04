package io.github.mohnstollen.timer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mohnstollen.timer.R
import io.github.mohnstollen.timer.data.Store
import io.github.mohnstollen.timer.logic.TimeCalc
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** Presets verwalten: Reihenfolge per Drag & Drop (P3), Tippen zum Bearbeiten (P1). */
@Composable
fun PresetsReorderScreen(onBack: () -> Unit, navigate: (String) -> Unit) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val presets by store.presets.collectAsStateWithLifecycle()
    var list by remember(presets) { mutableStateOf(presets) }
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val fromIdx = list.indexOfFirst { it.id == from.key }
        val toIdx = list.indexOfFirst { it.id == to.key }
        if (fromIdx >= 0 && toIdx >= 0) {
            list = list.toMutableList().apply { add(toIdx, removeAt(fromIdx)) }
        }
    }

    Scaffold(
        topBar = { BackTopBar(stringResource(R.string.edit_presets), onBack) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { navigate("edit:new") },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text(stringResource(R.string.new_preset)) },
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            item(key = "hint") {
                Text(
                    stringResource(R.string.hint_reorder),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(list, key = { it.id }) { p ->
                ReorderableItem(reorderState, key = p.id) { dragging ->
                    Card(
                        elevation = CardDefaults.cardElevation(defaultElevation = if (dragging) 8.dp else 1.dp),
                        modifier = Modifier.fillMaxWidth().clickable { navigate("edit:${p.id}") },
                    ) {
                        Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(p.emoji ?: "⏱️", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
                                Text(p.name, style = MaterialTheme.typography.titleMedium)
                                Text(TimeCalc.minutesLabel(p.minutes), style = MaterialTheme.typography.bodyMedium)
                            }
                            IconButton(
                                onClick = {},
                                modifier = Modifier.draggableHandle(onDragStopped = {
                                    store.updatePresets { list }
                                }),
                            ) {
                                Icon(Icons.Default.Menu, stringResource(R.string.drag))
                            }
                        }
                    }
                }
            }
        }
    }
}
