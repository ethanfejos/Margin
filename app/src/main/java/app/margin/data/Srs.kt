package app.margin.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The review ladder: a thought kept today comes back after 1 day, then 3 days,
 * 1 week, 3 weeks and 2 months. Recalling it moves it up a rung; a shaky answer
 * keeps it on the same rung; a miss sends it back to the start. After the last
 * rung it has settled and stops coming back.
 */
object Srs {
    val intervalsDays = intArrayOf(1, 3, 7, 21, 60)

    enum class Grade(val label: String) {
        GOT_IT("Got it"),
        PARTLY("Partly"),
        MISSED("Missed"),
    }

    fun firstDue(now: Long = System.currentTimeMillis()): Long = dayStartPlus(now, intervalsDays[0])

    fun review(t: Thought, grade: Grade, now: Long = System.currentTimeMillis()): Thought {
        val newStage = when (grade) {
            Grade.GOT_IT -> t.stage + 1
            Grade.PARTLY -> t.stage
            Grade.MISSED -> 0
        }
        val due = if (newStage >= intervalsDays.size) null else dayStartPlus(now, intervalsDays[newStage])
        return t.copy(
            stage = newStage,
            dueAt = due,
            lastReviewedAt = now,
            reviews = t.reviews + 1,
            lapses = t.lapses + if (grade == Grade.MISSED) 1 else 0,
            lastGrade = grade.name,
        )
    }

    fun stageLabel(t: Thought): String = when {
        t.dueAt == null -> "Settled"
        else -> "Rung ${t.stage + 1} of ${intervalsDays.size}"
    }

    fun dueLabel(t: Thought, now: Long = System.currentTimeMillis()): String {
        val due = t.dueAt ?: return "Settled"
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val dueDay = Instant.ofEpochMilli(due).atZone(zone).toLocalDate()
        val days = java.time.temporal.ChronoUnit.DAYS.between(today, dueDay)
        return when {
            days <= 0 -> "Due today"
            days == 1L -> "Back tomorrow"
            days < 14 -> "Back in $days days"
            days < 60 -> "Back in ${days / 7} weeks"
            else -> "Back in ${days / 30} months"
        }
    }

    private fun dayStartPlus(now: Long, days: Int): Long {
        val zone = ZoneId.systemDefault()
        val day: LocalDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(days.toLong())
        return day.atStartOfDay(zone).toInstant().toEpochMilli()
    }
}
