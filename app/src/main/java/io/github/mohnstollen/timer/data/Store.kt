package io.github.mohnstollen.timer.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import io.github.mohnstollen.timer.widget.TimerWidgetProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Zentraler Zustand der App. Alles liegt als JSON in SharedPreferences und wird bei jeder
 * Änderung sofort (synchron) geschrieben – Broadcast-Receiver können direkt danach beendet werden.
 */
class Store private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("timer_state", Context.MODE_PRIVATE)
    private val lock = Any()
    private val appContext = context.applicationContext

    private val _presets = MutableStateFlow(load("presets", emptyList(), Json::presetsFromJson))
    private val _timers = MutableStateFlow(load("timers", emptyList(), Json::timersFromJson))
    private val _settings = MutableStateFlow(load("settings", Settings(), Json::settingsFromJson))
    private val _stats = MutableStateFlow(load("stats", emptyMap(), Json::statsFromJson))

    val presets: StateFlow<List<Preset>> = _presets.asStateFlow()
    val timers: StateFlow<List<ActiveTimer>> = _timers.asStateFlow()
    val settings: StateFlow<Settings> = _settings.asStateFlow()
    val stats: StateFlow<Map<String, DayStat>> = _stats.asStateFlow()

    init {
        if (!prefs.getBoolean("seeded", false)) {
            val defaults = listOf(
                Preset(1, "Tee", 3, emoji = "🍵", color = 0xFF81C784.toInt()),
                Preset(2, "10 Minuten", 10, emoji = "⏲️", color = 0xFF64B5F6.toInt()),
                Preset(3, "Pomodoro", 25, emoji = "🍅", color = 0xFFE57373.toInt()),
            )
            _presets.value = defaults
            prefs.edit()
                .putString("presets", Json.presetsToJson(defaults))
                .putLong("nextPresetId", 4)
                .putBoolean("seeded", true)
                .commit()
        }
    }

    private fun <T> load(key: String, default: T, parse: (String) -> T): T {
        val raw = prefs.getString(key, null) ?: return default
        return try {
            parse(raw)
        } catch (e: Exception) {
            Log.e("Store", "Konnte $key nicht lesen", e)
            default
        }
    }

    // --- Presets ---

    fun newPresetId(): Long = synchronized(lock) {
        val id = prefs.getLong("nextPresetId", 1)
        prefs.edit().putLong("nextPresetId", id + 1).commit()
        id
    }

    fun updatePresets(transform: (List<Preset>) -> List<Preset>) = synchronized(lock) {
        val next = transform(_presets.value)
        prefs.edit().putString("presets", Json.presetsToJson(next)).commit()
        _presets.value = next
        TimerWidgetProvider.updateAll(appContext)
    }

    fun savePreset(p: Preset) = updatePresets { list ->
        if (list.any { it.id == p.id }) list.map { if (it.id == p.id) p else it } else list + p
    }

    fun deletePreset(id: Long) = updatePresets { list -> list.filterNot { it.id == id } }

    // --- Laufende Timer ---

    fun newTimerId(): Int = synchronized(lock) {
        val id = prefs.getInt("nextTimerId", 1)
        // Wrap-around, damit PendingIntent-RequestCodes klein bleiben.
        prefs.edit().putInt("nextTimerId", if (id >= 1_000_000) 1 else id + 1).commit()
        id
    }

    /** Ändert die Timer-Liste atomar und liefert (alt, neu). */
    fun updateTimers(transform: (List<ActiveTimer>) -> List<ActiveTimer>): Pair<List<ActiveTimer>, List<ActiveTimer>> =
        synchronized(lock) {
            val old = _timers.value
            val next = transform(old)
            if (next != old) {
                prefs.edit().putString("timers", Json.timersToJson(next)).commit()
                _timers.value = next
            }
            old to next
        }

    // --- Einstellungen & Statistik ---

    fun updateSettings(transform: (Settings) -> Settings) = synchronized(lock) {
        val next = transform(_settings.value)
        prefs.edit().putString("settings", Json.settingsToJson(next)).commit()
        _settings.value = next
    }

    fun addPomodoro(day: String, focusMinutes: Int) = synchronized(lock) {
        val cur = _stats.value[day] ?: DayStat()
        val next = _stats.value + (day to DayStat(cur.pomodoros + 1, cur.focusMinutes + focusMinutes))
        prefs.edit().putString("stats", Json.statsToJson(next)).commit()
        _stats.value = next
    }

    // --- Widgets: welche Presets zeigt welches Widget ---

    fun widgetPresets(widgetId: Int): List<Long>? = synchronized(lock) {
        loadWidgets()[widgetId]
    }

    fun setWidgetPresets(widgetId: Int, presetIds: List<Long>?) = synchronized(lock) {
        val all = loadWidgets().toMutableMap()
        if (presetIds == null) all.remove(widgetId) else all[widgetId] = presetIds
        prefs.edit().putString("widgets", Json.widgetsToJson(all)).commit()
    }

    private fun loadWidgets(): Map<Int, List<Long>> = load("widgets", emptyMap(), Json::widgetsFromJson)

    companion object {
        @Volatile
        private var instance: Store? = null

        fun get(context: Context): Store =
            instance ?: synchronized(this) {
                instance ?: Store(context).also { instance = it }
            }

        /** Nur für Tests: Zustand verwerfen, damit jeder Test frisch startet. */
        internal fun resetForTest() {
            instance = null
        }
    }
}
