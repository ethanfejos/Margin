package app.margin.data

import kotlinx.serialization.Serializable

@Serializable
enum class BookStatus { READING, FINISHED, WANT }

@Serializable
data class Book(
    val id: String,
    val title: String,
    val author: String,
    val coverUrl: String? = null,
    val totalPages: Int? = null,
    val currentPage: Int = 0,
    val status: BookStatus = BookStatus.READING,
    val addedAt: Long,
    val finishedAt: Long? = null,
)

/**
 * One sentence the reader chose to keep.
 *
 * [anchor] is a short cue (a few words) used as the prompt when the thought comes back.
 * [stage] is how far along the review ladder the thought is (see [Srs]).
 * [dueAt] is local midnight of the day it should come back; null means it has settled.
 */
@Serializable
data class Thought(
    val id: String,
    val bookId: String,
    val chapter: String,
    val text: String,
    val anchor: String,
    val createdAt: Long,
    val stage: Int = 0,
    val dueAt: Long? = null,
    val lastReviewedAt: Long? = null,
    val reviews: Int = 0,
    val lapses: Int = 0,
    val lastGrade: String? = null,
)

@Serializable
data class ReadingSession(
    val id: String,
    val bookId: String,
    val start: Long,
    val end: Long,
)

@Serializable
data class ActiveTimer(
    val bookId: String,
    val startedAt: Long,
)

@Serializable
data class Settings(
    val apiKey: String = "",
    val aiEnabled: Boolean = false,
    val remindersOn: Boolean = true,
)

@Serializable
data class AppData(
    val books: List<Book> = emptyList(),
    val thoughts: List<Thought> = emptyList(),
    val sessions: List<ReadingSession> = emptyList(),
    val activeTimer: ActiveTimer? = null,
    val settings: Settings = Settings(),
) {
    fun book(id: String): Book? = books.firstOrNull { it.id == id }

    fun thoughtsFor(bookId: String): List<Thought> =
        thoughts.filter { it.bookId == bookId }

    fun readingMillis(bookId: String): Long =
        sessions.filter { it.bookId == bookId }.sumOf { it.end - it.start }

    fun dueThoughts(now: Long = System.currentTimeMillis()): List<Thought> =
        thoughts.filter { it.dueAt != null && it.dueAt <= now }
            .sortedBy { it.dueAt }

    val aiReady: Boolean get() = settings.aiEnabled && settings.apiKey.isNotBlank()

    fun totalReadingMillis(): Long = sessions.sumOf { it.end - it.start }

    fun isDue(t: Thought, now: Long = System.currentTimeMillis()): Boolean = t.dueAt != null && t.dueAt <= now
}
