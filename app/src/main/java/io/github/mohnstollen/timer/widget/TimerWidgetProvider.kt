package io.github.mohnstollen.timer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import io.github.mohnstollen.timer.MainActivity
import io.github.mohnstollen.timer.R
import io.github.mohnstollen.timer.alarm.TimerEngine
import io.github.mohnstollen.timer.data.ActiveTimer
import io.github.mohnstollen.timer.data.Preset
import io.github.mohnstollen.timer.data.Store
import io.github.mohnstollen.timer.data.TimerState
import io.github.mohnstollen.timer.logic.TimeCalc
import io.github.mohnstollen.timer.ui.timerTitle

/**
 * Homescreen-Widget: oben laufende Timer mit Restzeit, darunter die beim Platzieren gewählten
 * Presets als Kacheln (ein Tipp startet). Die Anzahl der Kacheln richtet sich nach der Größe.
 * Die Restzeit zählt ein Chronometer im Widget selbst herunter – es braucht keine Dauer-Updates.
 */
class TimerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { render(context, manager, it) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) {
        render(context, manager, id)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val store = Store.get(context)
        appWidgetIds.forEach { store.setWidgetPresets(it, null) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_START_PRESET) {
            val id = intent.getLongExtra(EXTRA_PRESET_ID, -1)
            Store.get(context).presets.value.firstOrNull { it.id == id }?.let { TimerEngine.startPreset(context, it) }
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_START_PRESET = "io.github.mohnstollen.timer.WIDGET_START_PRESET"
        const val EXTRA_PRESET_ID = "preset_id"

        // Maße in dp (müssen zu den Layouts passen)
        private const val PADDING = 12
        private const val TIMER_ROW = 30
        private const val TILE_ROW = 56
        private const val TILE_MIN_WIDTH = 72
        private const val MAX_COLUMNS = 6
        private const val MAX_TIMER_ROWS = 4

        fun updateAll(ctx: Context) {
            try {
                val manager = AppWidgetManager.getInstance(ctx) ?: return
                val ids = manager.getAppWidgetIds(ComponentName(ctx, TimerWidgetProvider::class.java))
                ids.forEach { render(ctx, manager, it) }
            } catch (e: Exception) {
                Log.w("TimerWidget", "Widget-Update fehlgeschlagen", e)
            }
        }

        fun render(ctx: Context, manager: AppWidgetManager, widgetId: Int) {
            val opts = manager.getAppWidgetOptions(widgetId)
            // Hochformat: minWidth × maxHeight
            val w = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 250
            val h = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 180
            manager.updateAppWidget(widgetId, build(ctx, widgetId, w, h))
        }

        /** Baut das Widget für [widthDp] × [heightDp]. */
        fun build(ctx: Context, widgetId: Int, widthDp: Int, heightDp: Int): RemoteViews {
            val store = Store.get(ctx)
            val allPresets = store.presets.value
            val selectedIds = store.widgetPresets(widgetId)
            val presets = if (selectedIds == null) allPresets.take(4)
            else allPresets.filter { it.id in selectedIds } // Reihenfolge wie in der App
            val timers = store.timers.value.sortedWith(
                compareByDescending<ActiveTimer> { it.ringing || it.state == TimerState.DONE }
                    .thenBy { it.state == TimerState.PAUSED }
                    .thenBy { it.endAt },
            )

            val innerW = widthDp - PADDING
            val innerH = heightDp - PADDING
            val reserveTiles = if (presets.isNotEmpty()) TILE_ROW else 0
            val timerRows = when {
                timers.isEmpty() -> 0
                else -> ((innerH - reserveTiles) / TIMER_ROW).coerceIn(1, MAX_TIMER_ROWS).coerceAtMost(timers.size)
            }
            val cols = (innerW / TILE_MIN_WIDTH).coerceIn(1, MAX_COLUMNS)
            var tileRows = ((innerH - timerRows * TIMER_ROW) / TILE_ROW).coerceAtLeast(0)
            if (tileRows == 0 && timerRows == 0 && presets.isNotEmpty()) tileRows = 1

            val root = RemoteViews(ctx.packageName, R.layout.widget_root)
            root.removeAllViews(R.id.widget_timers)
            root.removeAllViews(R.id.widget_tiles)

            // Laufende Timer
            val hidden = timers.size - timerRows
            timers.take(timerRows).forEachIndexed { i, t ->
                val extra = if (i == timerRows - 1 && hidden > 0) "  +$hidden" else ""
                root.addView(R.id.widget_timers, timerRow(ctx, t, extra))
            }

            // Preset-Kacheln in Zeilen
            val shown = presets.take(cols * tileRows)
            shown.chunked(cols).forEach { rowPresets ->
                val row = RemoteViews(ctx.packageName, R.layout.widget_tile_row)
                rowPresets.forEach { row.addView(R.id.widget_tile_row, tile(ctx, it)) }
                // Leere Plätze auffüllen, damit Kacheln gleich breit bleiben
                repeat(cols - rowPresets.size) {
                    row.addView(R.id.widget_tile_row, RemoteViews(ctx.packageName, R.layout.widget_tile_spacer))
                }
                root.addView(R.id.widget_tiles, row)
            }

            // Leer: Hinweis, Tipp öffnet die Einrichtung
            val empty = presets.isEmpty() && timers.isEmpty()
            root.setViewVisibility(R.id.widget_empty, if (empty) View.VISIBLE else View.GONE)
            root.setOnClickPendingIntent(R.id.widget_empty, configIntent(ctx, widgetId))
            return root
        }

        private fun timerRow(ctx: Context, t: ActiveTimer, extra: String): RemoteViews {
            val v = RemoteViews(ctx.packageName, R.layout.widget_timer_row)
            v.setTextViewText(R.id.widget_timer_title, timerTitle(ctx, t) + extra)
            when {
                t.ringing || t.state == TimerState.DONE -> {
                    v.setViewVisibility(R.id.widget_timer_chrono, View.GONE)
                    v.setViewVisibility(R.id.widget_timer_static, View.VISIBLE)
                    v.setTextViewText(R.id.widget_timer_static, ctx.getString(R.string.widget_expired))
                    v.setTextColor(R.id.widget_timer_static, ctx.getColor(R.color.widget_alert))
                }
                t.state == TimerState.PAUSED -> {
                    v.setViewVisibility(R.id.widget_timer_chrono, View.GONE)
                    v.setViewVisibility(R.id.widget_timer_static, View.VISIBLE)
                    v.setTextViewText(R.id.widget_timer_static, "⏸ " + TimeCalc.clock(t.remainingMs))
                    v.setTextColor(R.id.widget_timer_static, ctx.getColor(R.color.widget_text_secondary))
                }
                else -> {
                    // Chronometer zählt relativ zu elapsedRealtime herunter
                    val base = SystemClock.elapsedRealtime() + (t.endAt - System.currentTimeMillis())
                    v.setViewVisibility(R.id.widget_timer_static, View.GONE)
                    v.setViewVisibility(R.id.widget_timer_chrono, View.VISIBLE)
                    v.setChronometerCountDown(R.id.widget_timer_chrono, true)
                    v.setChronometer(R.id.widget_timer_chrono, base, null, true)
                }
            }
            v.setOnClickPendingIntent(
                R.id.widget_timer_row,
                PendingIntent.getActivity(
                    ctx, 0, Intent(ctx, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
            return v
        }

        private fun tile(ctx: Context, p: Preset): RemoteViews {
            val v = RemoteViews(ctx.packageName, R.layout.widget_tile)
            val bg = p.color ?: ctx.getColor(R.color.widget_tile_default)
            val fg = if (ColorUtils.calculateLuminance(bg) > 0.45) 0xDD000000.toInt() else 0xFFFFFFFF.toInt()
            v.setInt(R.id.widget_tile_bg, "setColorFilter", bg)
            v.setTextViewText(R.id.widget_tile_emoji, p.emoji ?: "⏱️")
            v.setTextViewText(R.id.widget_tile_name, p.name)
            v.setTextViewText(R.id.widget_tile_duration, TimeCalc.minutesLabel(p.minutes))
            v.setTextColor(R.id.widget_tile_name, fg)
            v.setTextColor(R.id.widget_tile_duration, fg)
            v.setOnClickPendingIntent(
                R.id.widget_tile,
                PendingIntent.getBroadcast(
                    ctx, p.id.toInt(),
                    Intent(ctx, TimerWidgetProvider::class.java)
                        .setAction(ACTION_START_PRESET)
                        .putExtra(EXTRA_PRESET_ID, p.id),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
            return v
        }

        private fun configIntent(ctx: Context, widgetId: Int): PendingIntent = PendingIntent.getActivity(
            ctx, widgetId,
            Intent(ctx, WidgetConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                .setData(Uri.parse("timer-widget://config/$widgetId")),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
