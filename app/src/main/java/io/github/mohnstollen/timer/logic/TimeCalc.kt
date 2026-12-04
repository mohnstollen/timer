package io.github.mohnstollen.timer.logic

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.ceil

/** Ergebnis von „Countdown bis Uhrzeit“. */
data class UntilTarget(
    val targetAt: Long,
    /** true, wenn die Uhrzeit heute schon vorbei war und deshalb morgen angenommen wird (U3). */
    val tomorrow: Boolean,
    val remainingMs: Long,
)

object TimeCalc {

    private val hhmm = DateTimeFormatter.ofPattern("HH:mm")
    private val dayFmt = DateTimeFormatter.ofPattern("EEE, dd.MM.")

    /** Nächster Zeitpunkt mit der Uhrzeit [hour]:[minute]. Liegt sie heute schon zurück → morgen. */
    fun until(now: ZonedDateTime, hour: Int, minute: Int): UntilTarget {
        var target = now.toLocalDate().atTime(hour, minute).atZone(now.zone)
        var tomorrow = false
        if (!target.isAfter(now)) {
            target = now.toLocalDate().plusDays(1).atTime(hour, minute).atZone(now.zone)
            tomorrow = true
        }
        val targetMs = target.toInstant().toEpochMilli()
        return UntilTarget(targetMs, tomorrow, targetMs - now.toInstant().toEpochMilli())
    }

    fun until(nowMs: Long, hour: Int, minute: Int, zone: ZoneId = ZoneId.systemDefault()): UntilTarget =
        until(Instant.ofEpochMilli(nowMs).atZone(zone), hour, minute)

    /** Laufende Restzeit als „h:mm:ss“ bzw. „mm:ss“ (aufgerundet auf volle Sekunden). */
    fun clock(ms: Long): String {
        val totalSec = ceil(ms.coerceAtLeast(0) / 1000.0).toLong()
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    /** Grobe Restzeit für Texte: „18 min“, „2 h 05 min“ (Minuten aufgerundet). */
    fun roughDuration(ms: Long): String {
        val totalMin = ceil(ms.coerceAtLeast(0) / 60_000.0).toLong()
        val h = totalMin / 60
        val m = totalMin % 60
        return if (h > 0) "%d h %02d min".format(h, m) else "$m min"
    }

    /** Dauer in Minuten als Text, z. B. „3 min“, „1 h 30 min“. */
    fun minutesLabel(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0 -> "$m min"
            m == 0 -> "$h h"
            else -> "$h h $m min"
        }
    }

    fun timeOfDay(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zone).format(hhmm)

    fun dayLabel(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zone).format(dayFmt)

    /** Schlüssel für die Tagesstatistik, z. B. „2026-12-04“. */
    fun dayKey(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate().toString()

    fun dayKey(date: LocalDate): String = date.toString()
}
