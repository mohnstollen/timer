package io.github.mohnstollen.timer.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.mohnstollen.timer.R
import kotlinx.coroutines.delay

/** Aktuelle Uhrzeit, die sich alle [periodMs] aktualisiert (nur solange sichtbar). */
@Composable
fun rememberNow(periodMs: Long = 250): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(periodMs) {
        while (true) {
            now = System.currentTimeMillis()
            delay(periodMs)
        }
    }
    return now
}

/** Fortschrittsring (L3). [progress] = verstrichener Anteil. */
@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    stroke: Dp = 8.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    track: Color = MaterialTheme.colorScheme.surfaceVariant,
    content: @Composable () -> Unit = {},
) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val sw = stroke.toPx()
            val d = this.size.minDimension - sw
            val tl = Offset(sw / 2, sw / 2)
            drawArc(track, 0f, 360f, false, tl, Size(d, d), style = Stroke(sw))
            drawArc(color, -90f, 360f * (1f - progress), false, tl, Size(d, d), style = Stroke(sw, cap = StrokeCap.Round))
        }
        content()
    }
}

/** Eingabe von Stunden + Minuten (keine Sekunden). */
@Composable
fun HourMinuteInput(
    hours: String,
    minutes: String,
    onHours: (String) -> Unit,
    onMinutes: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = hours,
            onValueChange = { v -> onHours(v.filter(Char::isDigit).take(2)) },
            label = { Text(stringResource(R.string.hours)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = minutes,
            onValueChange = { v -> onMinutes(v.filter(Char::isDigit).take(3)) },
            label = { Text(stringResource(R.string.minutes)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
    }
}

fun totalMinutes(hours: String, minutes: String): Int =
    (hours.toIntOrNull() ?: 0) * 60 + (minutes.toIntOrNull() ?: 0)

/** Anzeigename eines Tons. */
fun soundName(ctx: Context, uri: String?): String {
    if (uri == null) return ctx.getString(R.string.sound_default)
    val u = Uri.parse(uri)
    if (u.scheme == "content" && u.authority != "media" && u.authority != "settings") {
        try {
            ctx.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) return c.getString(0)
            }
        } catch (_: Exception) {
        }
    }
    return try {
        RingtoneManager.getRingtone(ctx, u)?.getTitle(ctx) ?: uri
    } catch (_: Exception) {
        uri
    }
}

/** Tonauswahl (A5): Standard, System-Ton oder eigene Datei. */
@Composable
fun SoundPicker(uri: String?, onChange: (String?) -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    var menu by rememberSaveable { mutableStateOf(false) }

    val systemPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val picked = res.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            onChange(picked?.toString())
        }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            try {
                ctx.contentResolver.takePersistableUriPermission(picked, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
            }
            onChange(picked.toString())
        }
    }

    Column(modifier) {
        Text(stringResource(R.string.sound), style = MaterialTheme.typography.labelLarge)
        Box {
            OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text(soundName(ctx, uri))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.sound_default)) }, onClick = {
                    menu = false
                    onChange(null)
                })
                DropdownMenuItem(text = { Text(stringResource(R.string.sound_system)) }, onClick = {
                    menu = false
                    systemPicker.launch(
                        Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM or RingtoneManager.TYPE_NOTIFICATION or RingtoneManager.TYPE_RINGTONE)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, uri?.let(Uri::parse)),
                    )
                })
                DropdownMenuItem(text = { Text(stringResource(R.string.sound_file)) }, onClick = {
                    menu = false
                    filePicker.launch(arrayOf("audio/*"))
                })
            }
        }
    }
}

/** Kontrastfarbe für Text auf einer Kachel. */
fun onColor(c: Color): Color {
    val l = 0.299 * c.red + 0.587 * c.green + 0.114 * c.blue
    return if (l > 0.6) Color(0xDD000000) else Color.White
}

val PresetColors = listOf(
    0xFFE57373, 0xFFFFB74D, 0xFFFFF176, 0xFF81C784,
    0xFF4DB6AC, 0xFF64B5F6, 0xFF9575CD, 0xFFF06292, 0xFFA1887F, 0xFF90A4AE,
).map { it.toInt() }
