package app.margin.data

import android.content.Context
import app.margin.notify.Notifications
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors

/**
 * All app data lives in one small JSON file in the app's private storage.
 * Every change replaces the in-memory snapshot and writes it to disk in the background.
 */
object Repository {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private lateinit var appContext: Context
    private lateinit var file: File
    private val writer = Executors.newSingleThreadExecutor()
    private val lock = Any()

    private val _data = MutableStateFlow(AppData())
    val data: StateFlow<AppData> = _data.asStateFlow()

    val current: AppData get() = _data.value

    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        file = File(appContext.filesDir, "margin.json")
        _data.value = runCatching { json.decodeFromString(AppData.serializer(), file.readText()) }
            .getOrDefault(AppData())
    }

    private fun update(transform: (AppData) -> AppData) {
        val snapshot: AppData
        synchronized(lock) {
            snapshot = transform(_data.value)
            _data.value = snapshot
        }
        val text = json.encodeToString(AppData.serializer(), snapshot)
        writer.execute {
            val tmp = File(file.parentFile, "margin.json.tmp")
            tmp.writeText(text)
            if (!tmp.renameTo(file)) {
                file.writeText(text)
                tmp.delete()
            }
        }
    }

    private fun newId() = UUID.randomUUID().toString()

    // ---------- Books ----------

    fun addBook(
        title: String,
        author: String,
        coverUrl: String?,
        totalPages: Int?,
        status: BookStatus = BookStatus.READING,
    ): String {
        val id = newId()
        update { d ->
            d.copy(
                books = listOf(
                    Book(
                        id = id,
                        title = title.trim(),
                        author = author.trim(),
                        coverUrl = coverUrl,
                        totalPages = totalPages,
                        status = status,
                        addedAt = System.currentTimeMillis(),
                    )
                ) + d.books
            )
        }
        return id
    }

    fun updateBook(id: String, change: (Book) -> Book) = update { d ->
        d.copy(books = d.books.map { if (it.id == id) change(it) else it })
    }

    fun setProgress(id: String, page: Int, totalPages: Int?) = updateBook(id) {
        it.copy(currentPage = page.coerceAtLeast(0), totalPages = totalPages)
    }

    fun setStatus(id: String, status: BookStatus) = updateBook(id) {
        when (status) {
            BookStatus.FINISHED -> it.copy(
                status = BookStatus.FINISHED,
                finishedAt = System.currentTimeMillis(),
                currentPage = it.totalPages ?: it.currentPage,
            )
            else -> it.copy(status = status, finishedAt = null)
        }
    }

    fun deleteBook(id: String) {
        if (current.activeTimer?.bookId == id) stopTimer()
        update { d ->
            d.copy(
                books = d.books.filterNot { it.id == id },
                thoughts = d.thoughts.filterNot { it.bookId == id },
                sessions = d.sessions.filterNot { it.bookId == id },
            )
        }
    }

    // ---------- Thoughts ----------

    fun keepThought(bookId: String, chapter: String, text: String, anchor: String) {
        val now = System.currentTimeMillis()
        update { d ->
            d.copy(
                thoughts = d.thoughts + Thought(
                    id = newId(),
                    bookId = bookId,
                    chapter = chapter.trim(),
                    text = text.trim(),
                    anchor = anchor.trim(),
                    createdAt = now,
                    dueAt = Srs.firstDue(now),
                )
            )
        }
    }

    fun editThought(id: String, chapter: String, text: String, anchor: String) = update { d ->
        d.copy(thoughts = d.thoughts.map {
            if (it.id == id) it.copy(chapter = chapter.trim(), text = text.trim(), anchor = anchor.trim()) else it
        })
    }

    fun deleteThought(id: String) = update { d ->
        d.copy(thoughts = d.thoughts.filterNot { it.id == id })
    }

    fun grade(thoughtId: String, grade: Srs.Grade) = update { d ->
        d.copy(thoughts = d.thoughts.map { if (it.id == thoughtId) Srs.review(it, grade) else it })
    }

    // ---------- Reading timer ----------

    fun startTimer(bookId: String) {
        if (current.activeTimer?.bookId == bookId) return
        if (current.book(bookId)?.status == BookStatus.WANT) setStatus(bookId, BookStatus.READING)
        if (current.activeTimer != null) stopTimer()
        val startedAt = System.currentTimeMillis()
        update { it.copy(activeTimer = ActiveTimer(bookId, startedAt)) }
        current.book(bookId)?.let { Notifications.showTimer(appContext, it, startedAt) }
    }

    fun stopTimer() {
        val active = current.activeTimer ?: return
        val end = System.currentTimeMillis()
        update { d ->
            val keep = end - active.startedAt >= 10_000L
            d.copy(
                activeTimer = null,
                sessions = if (keep) d.sessions + ReadingSession(newId(), active.bookId, active.startedAt, end) else d.sessions,
            )
        }
        Notifications.cancelTimer(appContext)
    }

    // ---------- Settings & backup ----------

    fun updateSettings(change: (Settings) -> Settings) = update { d -> d.copy(settings = change(d.settings)) }

    /** Replaces everything except settings with the contents of a JSON backup. */
    fun importBackup(text: String): Result<Int> = runCatching {
        val incoming = json.decodeFromString(AppData.serializer(), text)
        Notifications.cancelTimer(appContext)
        update { d -> incoming.copy(settings = d.settings, activeTimer = null) }
        incoming.thoughts.size
    }
}
