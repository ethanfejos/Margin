package app.margin.data

import android.content.Context
import app.margin.notify.Notifications
import app.margin.notify.SessionService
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
                ) + d.books,
                upNext = if (status == BookStatus.WANT) d.upNext + id else d.upNext,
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

    fun setStatus(id: String, status: BookStatus) = update { d ->
        d.copy(
            books = d.books.map {
                if (it.id != id) it else when (status) {
                    BookStatus.FINISHED -> it.copy(
                        status = BookStatus.FINISHED,
                        finishedAt = System.currentTimeMillis(),
                        currentPage = it.totalPages ?: it.currentPage,
                    )
                    else -> it.copy(status = status, finishedAt = null)
                }
            },
            upNext = when {
                status == BookStatus.WANT && id !in d.upNext -> d.upNext + id
                status != BookStatus.WANT -> d.upNext - id
                else -> d.upNext
            },
        )
    }

    fun deleteBook(id: String) {
        if (current.activeTimer?.bookId == id) stopTimer()
        update { d ->
            val books = d.books.filterNot { it.id == id }
            d.copy(
                books = books,
                thoughts = d.thoughts.filterNot { it.bookId == id },
                sessions = d.sessions.filterNot { it.bookId == id },
                shelves = d.shelves.map { it.copy(bookIds = it.bookIds - id) },
                upNext = d.upNext - id,
                sets = d.sets.filter { set -> books.any { it.setId == set.id } },
            )
        }
    }

    // ---------- Up next ----------

    fun reorderUpNext(ids: List<String>) = update { d -> d.copy(upNext = ids) }

    // ---------- Shelves ----------

    fun createShelf(name: String, bookIds: List<String> = emptyList()): String {
        val id = newId()
        update { d ->
            d.copy(shelves = d.shelves + Shelf(id, name.trim(), bookIds.distinct(), System.currentTimeMillis()))
        }
        return id
    }

    private fun updateShelf(id: String, change: (Shelf) -> Shelf) = update { d ->
        d.copy(shelves = d.shelves.map { if (it.id == id) change(it) else it })
    }

    fun renameShelf(id: String, name: String) = updateShelf(id) { it.copy(name = name.trim()) }

    fun setShelfSort(id: String, sort: String) = updateShelf(id) { it.copy(sort = sort) }

    fun setShelfBooks(id: String, bookIds: List<String>) = updateShelf(id) { it.copy(bookIds = bookIds.distinct()) }

    fun addToShelf(id: String, bookIds: List<String>) = updateShelf(id) { s ->
        s.copy(bookIds = s.bookIds + bookIds.filterNot { it in s.bookIds })
    }

    fun removeFromShelf(id: String, bookId: String) = updateShelf(id) { it.copy(bookIds = it.bookIds - bookId) }

    fun deleteShelf(id: String) = update { d -> d.copy(shelves = d.shelves.filterNot { it.id == id }) }

    /** Puts a book on exactly these shelves. */
    fun setBookShelves(bookId: String, shelfIds: Set<String>) = update { d ->
        d.copy(shelves = d.shelves.map { s ->
            val has = bookId in s.bookIds
            val want = s.id in shelfIds
            when {
                want && !has -> s.copy(bookIds = s.bookIds + bookId)
                !want && has -> s.copy(bookIds = s.bookIds - bookId)
                else -> s
            }
        })
    }

    // ---------- Multi-volume sets ----------

    fun createSet(title: String, author: String): String {
        val id = newId()
        update { d -> d.copy(sets = d.sets + BookSet(id, title.trim(), author.trim(), System.currentTimeMillis())) }
        return id
    }

    fun renameSet(id: String, title: String, author: String) = update { d ->
        d.copy(sets = d.sets.map { if (it.id == id) it.copy(title = title.trim(), author = author.trim()) else it })
    }

    /** Puts a book in a set as a given volume, or takes it out with setId = null. Empty sets are removed. */
    fun setBookSet(bookId: String, setId: String?, volume: Int?) = update { d ->
        val books = d.books.map {
            if (it.id == bookId) it.copy(setId = setId, volume = if (setId == null) null else volume) else it
        }
        d.copy(books = books, sets = d.sets.filter { set -> books.any { it.setId == set.id } })
    }

    fun deleteSet(id: String) = update { d ->
        d.copy(
            books = d.books.map { if (it.setId == id) it.copy(setId = null, volume = null) else it },
            sets = d.sets.filterNot { it.id == id },
        )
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
        SessionService.sync(appContext)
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
        SessionService.sync(appContext)
    }

    // ---------- Background sound ----------

    fun setSound(sound: Sound) {
        update { d -> d.copy(settings = d.settings.copy(sound = sound)) }
        SessionService.sync(appContext)
    }

    fun setFocus(on: Boolean) {
        update { d -> d.copy(settings = d.settings.copy(focusOn = on)) }
        SessionService.sync(appContext)
    }

    fun setAllowedApps(packages: List<String>) = update { d -> d.copy(settings = d.settings.copy(allowedApps = packages.distinct())) }

    fun setFloatingButton(on: Boolean) {
        update { d -> d.copy(settings = d.settings.copy(floatingButton = on)) }
        SessionService.sync(appContext)
    }

    fun setSoundVolume(v: Float) = update { d -> d.copy(settings = d.settings.copy(soundVolume = v.coerceIn(0f, 1f))) }

    // ---------- Settings & backup ----------

    fun updateSettings(change: (Settings) -> Settings) = update { d -> d.copy(settings = change(d.settings)) }

    /** Replaces everything except settings with the contents of a JSON backup. */
    fun importBackup(text: String): Result<Int> = runCatching {
        val incoming = json.decodeFromString(AppData.serializer(), text)
        Notifications.cancelTimer(appContext)
        update { d -> incoming.copy(settings = d.settings, activeTimer = null) }
        SessionService.sync(appContext)
        incoming.thoughts.size
    }
}
