package io.github.mohnstollen.timer.data

/** Gespeicherte Timer-Vorlage. Dauer nur in ganzen Minuten. */
data class Preset(
    val id: Long,
    val name: String,
    val minutes: Int,
    val emoji: String? = null,
    /** ARGB-Farbe der Kachel, null = Standardfarbe. */
    val color: Int? = null,
    /** Ton-URI, null = Standard-Ton aus den Einstellungen. */
    val soundUri: String? = null,
    val vibrate: Boolean = true,
)

enum class TimerKind { DURATION, UNTIL, POMODORO }

enum class TimerState {
    /** Läuft, [ActiveTimer.endAt] ist gültig. */
    RUNNING,
    /** Pausiert, [ActiveTimer.remainingMs] ist gültig. */
    PAUSED,
    /** Abgelaufen. Normale Timer klingeln, Pomodoro wartet ggf. auf Bestätigung der nächsten Phase. */
    DONE,
}

enum class PomodoroPhase { WORK, SHORT_BREAK, LONG_BREAK }

data class ActiveTimer(
    val id: Int,
    val label: String,
    val kind: TimerKind,
    val state: TimerState,
    /** Gesamtdauer des aktuellen Laufs (für den Fortschrittsring). */
    val totalMs: Long,
    /** Endzeitpunkt (Epoch-ms). Bei RUNNING das geplante Ende, bei DONE der Ablaufzeitpunkt. */
    val endAt: Long,
    /** Restzeit bei PAUSED. */
    val remainingMs: Long = 0,
    /** true, solange der Alarm für diesen Timer klingelt. */
    val ringing: Boolean = false,
    val emoji: String? = null,
    val color: Int? = null,
    val soundUri: String? = null,
    val vibrate: Boolean = true,
    val presetId: Long? = null,
    /** Bei UNTIL: die gewählte Zieluhrzeit (Epoch-ms). */
    val targetAt: Long? = null,
    /** Pomodoro: laufende Nummer der Arbeitsphase (1-basiert, zählt über Zyklen weiter). */
    val pomodoroRound: Int = 0,
    val pomodoroPhase: PomodoroPhase? = null,
)

data class PomodoroConfig(
    val workMin: Int = 25,
    val shortBreakMin: Int = 5,
    val longBreakMin: Int = 15,
    val roundsUntilLong: Int = 4,
    /** true = nächste Phase startet automatisch, false = erst nach Bestätigung. */
    val autoAdvance: Boolean = true,
    val soundUri: String? = null,
    val vibrate: Boolean = true,
)

data class Settings(
    /** null = System-Standard-Weckton. */
    val defaultSoundUri: String? = null,
    /** Klingeln endet automatisch nach X Minuten, 0 = nie. */
    val autoStopMinutes: Int = 10,
    val pomodoro: PomodoroConfig = PomodoroConfig(),
)

data class DayStat(val pomodoros: Int = 0, val focusMinutes: Int = 0)
