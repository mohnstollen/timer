package io.github.mohnstollen.timer.data

import org.json.JSONArray
import org.json.JSONObject

/** Serialisierung mit dem in Android eingebauten org.json – keine zusätzliche Bibliothek nötig. */
object Json {

    fun presetsToJson(list: List<Preset>): String = JSONArray().apply {
        list.forEach { p ->
            put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("minutes", p.minutes)
                putOpt("emoji", p.emoji)
                putOpt("color", p.color)
                putOpt("soundUri", p.soundUri)
                put("vibrate", p.vibrate)
            })
        }
    }.toString()

    fun presetsFromJson(s: String): List<Preset> {
        val arr = JSONArray(s)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Preset(
                id = o.getLong("id"),
                name = o.getString("name"),
                minutes = o.getInt("minutes"),
                emoji = o.optStringOrNull("emoji"),
                color = if (o.has("color")) o.getInt("color") else null,
                soundUri = o.optStringOrNull("soundUri"),
                vibrate = o.optBoolean("vibrate", true),
            )
        }
    }

    fun timersToJson(list: List<ActiveTimer>): String = JSONArray().apply {
        list.forEach { t ->
            put(JSONObject().apply {
                put("id", t.id)
                put("label", t.label)
                put("kind", t.kind.name)
                put("state", t.state.name)
                put("totalMs", t.totalMs)
                put("endAt", t.endAt)
                put("remainingMs", t.remainingMs)
                put("ringing", t.ringing)
                putOpt("emoji", t.emoji)
                putOpt("color", t.color)
                putOpt("soundUri", t.soundUri)
                put("vibrate", t.vibrate)
                putOpt("presetId", t.presetId)
                putOpt("targetAt", t.targetAt)
                put("pomodoroRound", t.pomodoroRound)
                putOpt("pomodoroPhase", t.pomodoroPhase?.name)
            })
        }
    }.toString()

    fun timersFromJson(s: String): List<ActiveTimer> {
        val arr = JSONArray(s)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            ActiveTimer(
                id = o.getInt("id"),
                label = o.getString("label"),
                kind = TimerKind.valueOf(o.getString("kind")),
                state = TimerState.valueOf(o.getString("state")),
                totalMs = o.getLong("totalMs"),
                endAt = o.getLong("endAt"),
                remainingMs = o.optLong("remainingMs", 0),
                ringing = o.optBoolean("ringing", false),
                emoji = o.optStringOrNull("emoji"),
                color = if (o.has("color")) o.getInt("color") else null,
                soundUri = o.optStringOrNull("soundUri"),
                vibrate = o.optBoolean("vibrate", true),
                presetId = if (o.has("presetId")) o.getLong("presetId") else null,
                targetAt = if (o.has("targetAt")) o.getLong("targetAt") else null,
                pomodoroRound = o.optInt("pomodoroRound", 0),
                pomodoroPhase = o.optStringOrNull("pomodoroPhase")?.let { PomodoroPhase.valueOf(it) },
            )
        }
    }

    fun settingsToJson(s: Settings): String = JSONObject().apply {
        putOpt("defaultSoundUri", s.defaultSoundUri)
        put("autoStopMinutes", s.autoStopMinutes)
        put("pomodoro", JSONObject().apply {
            val p = s.pomodoro
            put("workMin", p.workMin)
            put("shortBreakMin", p.shortBreakMin)
            put("longBreakMin", p.longBreakMin)
            put("roundsUntilLong", p.roundsUntilLong)
            put("autoAdvance", p.autoAdvance)
            putOpt("soundUri", p.soundUri)
            put("vibrate", p.vibrate)
        })
    }.toString()

    fun settingsFromJson(s: String): Settings {
        val o = JSONObject(s)
        val d = Settings()
        val p = o.optJSONObject("pomodoro")
        val dp = d.pomodoro
        return Settings(
            defaultSoundUri = o.optStringOrNull("defaultSoundUri"),
            autoStopMinutes = o.optInt("autoStopMinutes", d.autoStopMinutes),
            pomodoro = if (p == null) dp else PomodoroConfig(
                workMin = p.optInt("workMin", dp.workMin),
                shortBreakMin = p.optInt("shortBreakMin", dp.shortBreakMin),
                longBreakMin = p.optInt("longBreakMin", dp.longBreakMin),
                roundsUntilLong = p.optInt("roundsUntilLong", dp.roundsUntilLong),
                autoAdvance = p.optBoolean("autoAdvance", dp.autoAdvance),
                soundUri = p.optStringOrNull("soundUri"),
                vibrate = p.optBoolean("vibrate", dp.vibrate),
            ),
        )
    }

    fun statsToJson(stats: Map<String, DayStat>): String = JSONObject().apply {
        stats.forEach { (day, st) ->
            put(day, JSONObject().apply {
                put("pomodoros", st.pomodoros)
                put("focusMinutes", st.focusMinutes)
            })
        }
    }.toString()

    fun statsFromJson(s: String): Map<String, DayStat> {
        val o = JSONObject(s)
        return o.keys().asSequence().associateWith { day ->
            val d = o.getJSONObject(day)
            DayStat(d.optInt("pomodoros"), d.optInt("focusMinutes"))
        }
    }

    fun widgetsToJson(map: Map<Int, List<Long>>): String = JSONObject().apply {
        map.forEach { (id, presets) -> put(id.toString(), JSONArray(presets)) }
    }.toString()

    fun widgetsFromJson(s: String): Map<Int, List<Long>> {
        val o = JSONObject(s)
        return o.keys().asSequence().associate { key ->
            val arr = o.getJSONArray(key)
            key.toInt() to (0 until arr.length()).map { arr.getLong(it) }
        }
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (has(key) && !isNull(key)) getString(key) else null
}
