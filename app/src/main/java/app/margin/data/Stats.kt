package app.margin.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Reading time by day, worked out from the timer's sessions. */
object Stats {
    private val zone: ZoneId get() = ZoneId.systemDefault()

    fun dayOf(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    private fun startOf(day: LocalDate): Long = day.atStartOfDay(zone).toInstant().toEpochMilli()

    /** Millis read on each day. A session that runs past midnight is split between the two days. */
    fun byDay(sessions: List<ReadingSession>, running: ActiveTimer? = null, now: Long = System.currentTimeMillis()): Map<LocalDate, Long> {
        val out = HashMap<LocalDate, Long>()
        val all = sessions.map { it.start to it.end } + listOfNotNull(running?.let { it.startedAt to now })
        for ((start, end) in all) {
            var s = start
            while (s < end) {
                val day = dayOf(s)
                val next = startOf(day.plusDays(1))
                val e = minOf(end, next)
                out[day] = (out[day] ?: 0L) + (e - s)
                s = e
            }
        }
        return out
    }

    /** Days in a row with any reading, ending today (or yesterday, if today has none yet). */
    fun streak(byDay: Map<LocalDate, Long>, today: LocalDate = LocalDate.now()): Int {
        var day = if ((byDay[today] ?: 0L) > 0L) today else today.minusDays(1)
        var n = 0
        while ((byDay[day] ?: 0L) > 0L) {
            n++
            day = day.minusDays(1)
        }
        return n
    }

    fun sessionsOn(day: LocalDate, sessions: List<ReadingSession>): List<ReadingSession> =
        sessions.filter { dayOf(it.start) == day }.sortedBy { it.start }

    fun formatMins(ms: Long): String {
        val m = ms / 60_000
        return when {
            m < 60 -> "$m min"
            m % 60 == 0L -> "${m / 60} h"
            else -> "${m / 60} h ${m % 60} m"
        }
    }
}
