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
    /** Multi-volume set this book belongs to, and its volume number in it. */
    val setId: String? = null,
    val volume: Int? = null,
)

/** A named shelf of books, like a folder. A book can sit on several shelves. */
@Serializable
data class Shelf(
    val id: String,
    val name: String,
    val bookIds: List<String> = emptyList(),
    val createdAt: Long,
    /** "added", "title", "author" or "colour". */
    val sort: String = "added",
)

/** A multi-volume work, such as Reformed Dogmatics I-IV. Volumes are Books with this setId. */
@Serializable
data class BookSet(
    val id: String,
    val title: String,
    val author: String,
    val createdAt: Long,
)

@Serializable
enum class Sound { NONE, RAIN, FIRE, LIBRARY }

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
    val sound: Sound = Sound.NONE,
    val soundVolume: Float = 0.6f,
    /** Focus mode: Do Not Disturb plus blocking other apps while the timer runs. */
    val focusOn: Boolean = false,
    /** Package names that stay usable during focus. Null until first set up. */
    val allowedApps: List<String>? = null,
    /** Floating + button over other apps while the timer runs. */
    val floatingButton: Boolean = true,
)

@Serializable
data class AppData(
    val books: List<Book> = emptyList(),
    val thoughts: List<Thought> = emptyList(),
    val sessions: List<ReadingSession> = emptyList(),
    val activeTimer: ActiveTimer? = null,
    val settings: Settings = Settings(),
    val shelves: List<Shelf> = emptyList(),
    val sets: List<BookSet> = emptyList(),
    /** Want-to-read books in the order the reader plans to read them. */
    val upNext: List<String> = emptyList(),
) {
    fun shelf(id: String): Shelf? = shelves.firstOrNull { it.id == id }

    fun shelvesFor(bookId: String): List<Shelf> = shelves.filter { bookId in it.bookIds }

    fun set(id: String): BookSet? = sets.firstOrNull { it.id == id }

    fun volumes(setId: String): List<Book> =
        books.filter { it.setId == setId }.sortedWith(compareBy<Book> { it.volume ?: Int.MAX_VALUE }.thenBy { it.title })

    fun upNextBooks(): List<Book> = upNext.mapNotNull { id -> book(id)?.takeIf { it.status == BookStatus.WANT } }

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
