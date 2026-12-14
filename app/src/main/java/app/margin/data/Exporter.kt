package app.margin.data

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object Exporter {
    private val dateFmt = DateTimeFormatter.ofPattern("d MMM yyyy")

    private fun date(ms: Long): String =
        Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFmt)

    /** One Markdown file: a section per book, thoughts grouped by chapter. Works well dropped into Obsidian. */
    fun markdown(d: AppData): String = buildString {
        appendLine("# Kept thoughts")
        appendLine()
        appendLine("_Exported ${date(System.currentTimeMillis())}_")
        appendLine()
        for (book in d.books) {
            val thoughts = d.thoughtsFor(book.id)
            appendLine("## ${book.title}")
            if (book.author.isNotBlank()) appendLine("*${book.author}*")
            val mins = d.readingMillis(book.id) / 60_000
            val status = when {
                book.status == BookStatus.FINISHED && book.finishedAt != null -> "Finished ${date(book.finishedAt)}"
                book.status == BookStatus.WANT -> "Want to read"
                else -> "Reading"
            }
            appendLine()
            appendLine("$status · ${formatMinutes(mins)} read · ${thoughts.size} thoughts")
            val shelves = d.shelvesFor(book.id).map { it.name }
            if (shelves.isNotEmpty()) appendLine("Shelves: ${shelves.joinToString(", ")}")
            book.setId?.let { d.set(it) }?.let { appendLine("Set: ${it.title}, volume ${book.volume ?: "?"}") }
            appendLine()
            thoughts.groupBy { it.chapter.ifBlank { "No chapter" } }
                .toSortedMap(chapterOrder)
                .forEach { (chapter, list) ->
                    appendLine("### $chapter")
                    appendLine()
                    list.sortedBy { it.createdAt }.forEach { t ->
                        appendLine("- ${t.text}")
                        if (t.anchor.isNotBlank()) appendLine("  - Anchor: ${t.anchor}")
                    }
                    appendLine()
                }
        }
    }

    /** Full backup, without the API key. */
    fun json(d: AppData): String =
        Repository.json.encodeToString(AppData.serializer(), d.copy(settings = Settings(), activeTimer = null))

    fun formatMinutes(mins: Long): String = when {
        mins < 60 -> "${mins} min"
        else -> "${mins / 60} h ${mins % 60} min"
    }

    /** Sorts "Chapter 2" before "Chapter 10"; anything without a number falls back to text order. */
    val chapterOrder: Comparator<String> = Comparator { a, b ->
        val na = Regex("\\d+").find(a)?.value?.toIntOrNull()
        val nb = Regex("\\d+").find(b)?.value?.toIntOrNull()
        when {
            na != null && nb != null && na != nb -> na.compareTo(nb)
            na != null && nb == null -> -1
            na == null && nb != null -> 1
            else -> a.compareTo(b, ignoreCase = true)
        }
    }
}
