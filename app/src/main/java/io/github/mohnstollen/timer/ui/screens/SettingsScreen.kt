package io.github.mohnstollen.timer.ui.screens

import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mohnstollen.timer.BuildConfigInfo
import io.github.mohnstollen.timer.R
import io.github.mohnstollen.timer.alarm.AlarmScheduler
import io.github.mohnstollen.timer.data.Store
import io.github.mohnstollen.timer.ui.SoundPicker

@Composable
fun SettingsScreen(resumeTick: Int, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val settings by store.settings.collectAsStateWithLifecycle()
    var menu by rememberSaveable { mutableStateOf(false) }

    Scaffold(topBar = { BackTopBar(stringResource(R.string.settings), onBack) }) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = SpacedColumn,
        ) {
            SectionHeader(stringResource(R.string.alarm))
            Text(stringResource(R.string.default_sound_desc), style = MaterialTheme.typography.bodySmall)
            SoundPicker(settings.defaultSoundUri, { v -> store.updateSettings { it.copy(defaultSoundUri = v) } }, Modifier.fillMaxWidth())

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.auto_stop), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Box {
                    OutlinedButton(onClick = { menu = true }) { Text(autoStopLabel(settings.autoStopMinutes)) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        listOf(0, 1, 2, 5, 10, 15, 30).forEach { v ->
                            DropdownMenuItem(text = { Text(autoStopLabel(v)) }, onClick = {
                                menu = false
                                store.updateSettings { it.copy(autoStopMinutes = v) }
                            })
                        }
                    }
                }
            }

            SectionHeader(stringResource(R.string.permissions))
            Permissions(resumeTick)

            SectionHeader(stringResource(R.string.about))
            Text(
                stringResource(R.string.about_text, BuildConfigInfo.versionName(ctx)),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun autoStopLabel(min: Int) =
    if (min == 0) stringResource(R.string.never) else stringResource(R.string.after_min, min)

@Composable
private fun Permissions(resumeTick: Int) {
    val ctx = LocalContext.current
    val pkg = Uri.parse("package:${ctx.packageName}")
    val notif = remember(resumeTick) {
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
    val fullScreen = remember(resumeTick) {
        Build.VERSION.SDK_INT < 34 || ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
    }
    val exact = remember(resumeTick) { AlarmScheduler.canScheduleExact(ctx) }

    PermissionRow(stringResource(R.string.perm_row_notifications), notif) {
        ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
    }
    PermissionRow(stringResource(R.string.perm_row_fullscreen), fullScreen) {
        if (Build.VERSION.SDK_INT >= 34) ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg))
    }
    PermissionRow(stringResource(R.string.perm_row_exact), exact) {
        if (Build.VERSION.SDK_INT >= 31) ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg))
    }
}

@Composable
private fun PermissionRow(label: String, granted: Boolean, open: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(if (granted) R.string.granted else R.string.not_granted),
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
        }
        TextButton(onClick = open) { Text(stringResource(R.string.open)) }
    }
}
