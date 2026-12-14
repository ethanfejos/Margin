package app.margin.data

/**
 * Obsidian-style #tags and [[links]] inside a thought's text.
 *
 * Tags may nest with "/": #covenant/grace is a child of #covenant. Matching is case-insensitive.
 * A link [[Name]] points at the thought whose anchor is Name.
 */
object Tags {
    private val tagRegex = Regex("(?<![\\p{L}\\p{N}_/#&])#([\\p{L}\\p{N}_\\-/]*[\\p{L}_\\-][\\p{L}\\p{N}_\\-/]*)")
    private val linkRegex = Regex("\\[\\[([^\\[\\]\\n]{1,120})]]")

    /** Tags in a thought (text and anchor), lower case, without the #, in order of first use. */
    fun of(t: Thought): List<String> = extract(t.anchor + " " + t.text)

    fun extract(text: String): List<String> =
        tagRegex.findAll(text)
            .map { it.groupValues[1].trim('/').lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()

    /** Character ranges of #tags, for highlighting. */
    fun tagRanges(text: String): List<IntRange> = tagRegex.findAll(text).map { it.range }.toList()

    /** Character ranges of [[links]], for highlighting. */
    fun linkRanges(text: String): List<IntRange> = linkRegex.findAll(text).map { it.range }.toList()

    /** Names inside [[ ]] in a thought's text. */
    fun links(t: Thought): List<String> =
        linkRegex.findAll(t.text).map { it.groupValues[1].trim() }.filter { it.isNotEmpty() }.distinct().toList()

    /** True if the thought has [tag] or one of its children. */
    fun has(t: Thought, tag: String): Boolean {
        val want = tag.lowercase()
        return of(t).any { it == want || it.startsWith("$want/") }
    }

    /** Every tag path in use, with its parents, mapped to how many thoughts carry it or a child of it. */
    fun counts(thoughts: List<Thought>): Map<String, Int> {
        val out = HashMap<String, Int>()
        for (t in thoughts) {
            val paths = HashSet<String>()
            for (tag in of(t)) {
                val parts = tag.split('/')
                for (i in parts.indices) paths.add(parts.subList(0, i + 1).joinToString("/"))
            }
            for (p in paths) out[p] = (out[p] ?: 0) + 1
        }
        return out
    }

    /** The thought a [[link]] points at: same anchor, ignoring case. */
    fun resolve(name: String, thoughts: List<Thought>): Thought? {
        val n = name.trim().lowercase()
        return thoughts.firstOrNull { it.anchor.trim().lowercase() == n }
    }

    /** Thoughts this one links to, and thoughts that link to it. */
    fun linked(t: Thought, thoughts: List<Thought>): List<Thought> {
        val out = links(t).mapNotNull { resolve(it, thoughts) }.toMutableList()
        val me = t.anchor.trim().lowercase()
        if (me.isNotEmpty()) {
            thoughts.filter { o -> o.id != t.id && links(o).any { it.lowercase() == me } }.forEach { out.add(it) }
        }
        return out.filter { it.id != t.id }.distinctBy { it.id }
    }

    /** If the text ends inside an unfinished "[[...", the part typed after the brackets. */
    fun openLinkQuery(text: String): String? {
        val i = text.lastIndexOf("[[")
        if (i < 0) return null
        val rest = text.substring(i + 2)
        if (rest.contains("]]") || rest.contains('\n') || rest.length > 60) return null
        return rest
    }

    /** If the text ends inside a #tag being typed, the part after the #. */
    fun openTagQuery(text: String): String? {
        val m = Regex("(?:^|\\s)#([\\p{L}\\p{N}_\\-/]*)$").find(text) ?: return null
        return m.groupValues[1]
    }
}
