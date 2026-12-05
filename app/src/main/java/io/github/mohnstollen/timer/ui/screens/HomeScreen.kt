@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package io.github.mohnstollen.timer.ui.screens

import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mohnstollen.timer.R
import io.github.mohnstollen.timer.alarm.AlarmScheduler
import io.github.mohnstollen.timer.alarm.TimerEngine
import io.github.mohnstollen.timer.data.Preset
import io.github.mohnstollen.timer.data.Store
import io.github.mohnstollen.timer.logic.TimeCalc
import io.github.mohnstollen.timer.ui.DurationWheels
import io.github.mohnstollen.timer.ui.onColor
import io.github.mohnstollen.timer.ui.rememberNow

@Composable
fun HomeScreen(
    resumeTick: Int,
    onRequestNotifications: () -> Unit,
    navigate: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val presets by store.presets.collectAsStateWithLifecycle()
    val timers by store.timers.collectAsStateWithLifecycle()
    val now = rememberNow()
    var quickDialog by rememberSaveable { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = { navigate("presets") }) {
                        Icon(Icons.Default.Edit, stringResource(R.string.edit_presets))
                    }
                    IconButton(onClick = { navigate("settings") }) {
                        Icon(Icons.Default.Settings, stringResource(R.string.settings))
                    }
                },
            )
        },
        bottomBar = {
            BottomAppBar {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(onClick = { quickDialog = true }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.quick_timer), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(onClick = { navigate("until") }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.until_time), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(onClick = { navigate("pomodoro") }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.pomodoro), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "perm") {
                PermissionBanners(resumeTick, onRequestNotifications)
            }
            if (timers.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "h_running") {
                    SectionHeader(stringResource(R.string.running))
                }
                items(timers, key = { "t${it.id}" }, span = { GridItemSpan(maxLineSpan) }) { t ->
                    TimerCard(t, now, onOpen = { navigate("timer:${t.id}") })
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }, key = "h_presets") {
                SectionHeader(stringResource(R.string.presets))
            }
            items(presets, key = { "p${it.id}" }) { p ->
                PresetTile(
                    p,
                    onStart = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        TimerEngine.startPreset(ctx, p)
                    },
                    onEdit = { navigate("edit:${p.id}") },
                )
            }
            item(key = "add") {
                OutlinedCard(
                    modifier = Modifier.height(112.dp).combinedClickable(onClick = { navigate("edit:new") }),
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Add, null)
                            Text(stringResource(R.string.new_preset))
                        }
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }, key = "hint") {
                Text(
                    stringResource(R.string.hint_long_press),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (quickDialog) {
        QuickTimerDialog(onDismiss = { quickDialog = false })
    }
}

@Composable
fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun PresetTile(p: Preset, onStart: () -> Unit, onEdit: () -> Unit) {
    val bg = p.color?.let { Color(it) } ?: MaterialTheme.colorScheme.secondaryContainer
    val fg = p.color?.let { onColor(Color(it)) } ?: MaterialTheme.colorScheme.onSecondaryContainer
    Card(
        colors = CardDefaults.cardColors(containerColor = bg, contentColor = fg),
        modifier = Modifier.height(112.dp).combinedClickable(onClick = onStart, onLongClick = onEdit),
    ) {
        Column(Modifier.padding(14.dp).fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Text(p.emoji ?: "⏱️", style = MaterialTheme.typography.headlineMedium)
            Column {
                Text(p.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(TimeCalc.minutesLabel(p.minutes), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun QuickTimerDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var h by rememberSaveable { mutableIntStateOf(0) }
    var m by rememberSaveable { mutableIntStateOf(5) }
    var name by rememberSaveable { mutableStateOf("") }
    val total = h * 60 + m
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.quick_timer)) },
        text = {
            QuickTimerContent(h, m, name, { nh, nm -> h = nh; m = nm }, { name = it })
        },
        confirmButton = {
            TextButton(enabled = total > 0, onClick = {
                TimerEngine.startDuration(
                    ctx,
                    label = name.ifBlank { TimeCalc.minutesLabel(total) },
                    minutes = total,
                    emoji = "⏱️",
                )
                onDismiss()
            }) { Text(stringResource(R.string.start)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Inhalt des Schnell-Timer-Dialogs: Scrollräder für Stunden/Minuten und optionaler Name. */
@Composable
fun QuickTimerContent(
    hours: Int,
    minutes: Int,
    name: String,
    onDuration: (Int, Int) -> Unit,
    onName: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DurationWheels(hours, minutes, onDuration, Modifier.fillMaxWidth())
        Text(
            if (hours * 60 + minutes > 0) {
                stringResource(R.string.quick_preview, TimeCalc.minutesLabel(hours * 60 + minutes))
            } else {
                stringResource(R.string.quick_zero)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        OutlinedTextField(
            value = name,
            onValueChange = { onName(it.take(40)) },
            label = { Text(stringResource(R.string.name_optional)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Hinweise, falls Berechtigungen fehlen, die für einen zuverlässigen Alarm nötig sind. */
@Composable
private fun PermissionBanners(resumeTick: Int, onRequestNotifications: () -> Unit) {
    val ctx = LocalContext.current
    val missing = remember(resumeTick) {
        buildList {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
            ) add("notif")
            if (Build.VERSION.SDK_INT >= 34 &&
                !ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
            ) add("fullscreen")
            if (!AlarmScheduler.canScheduleExact(ctx)) add("exact")
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (m in missing) {
            val (text, action) = when (m) {
                "notif" -> stringResource(R.string.perm_notifications) to onRequestNotifications
                "fullscreen" -> stringResource(R.string.perm_fullscreen) to {
                    if (Build.VERSION.SDK_INT >= 34) {
                        ctx.startActivity(
                            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${ctx.packageName}")),
                        )
                    }
                }
                else -> stringResource(R.string.perm_exact) to {
                    if (Build.VERSION.SDK_INT >= 31) {
                        ctx.startActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}")),
                        )
                    }
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, null)
                    Spacer(Modifier.width(12.dp))
                    Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = action) { Text(stringResource(R.string.allow)) }
                }
            }
        }
    }
}
