package app.margin.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.net.HttpURLConnection
import java.net.URL

/**
 * Optional AI help, using the reader's own Anthropic API key:
 *  - tidy a kept thought and suggest a short anchor
 *  - judge whether a recalled answer matches the kept thought
 * The app works fully without it.
 */
object ClaudeClient {
    private const val MODEL = "claude-haiku-5-5"
    private const val ENDPOINT = "https://api.anthropic.com/v1/messages"
    private val json = Json { ignoreUnknownKeys = true }

    data class Polished(val thought: String, val anchor: String)
    data class Verdict(val grade: Srs.Grade, val note: String)

    suspend fun polish(apiKey: String, raw: String, book: Book): Polished {
        val system = """
            You help a reader keep one thought from a book they are reading.
            Rewrite their note as one clean, faithful sentence in their own voice. Fix grammar and
            filler from speech, but do not add ideas, quotes or facts that are not in the note.
            Keep every #tag and every [[link]] exactly as written.
            Then suggest an anchor: 2 to 5 words naming the idea, which will later be shown on its own
            as a memory cue, so it must not give the whole thought away.
            Reply with JSON only: {"thought": "...", "anchor": "..."}
        """.trimIndent()
        val user = "Book: ${book.title} by ${book.author}\nNote: $raw"
        val o = parseObject(call(apiKey, system, user))
        return Polished(
            thought = o["thought"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { raw },
            anchor = o["anchor"]?.jsonPrimitive?.content?.trim().orEmpty(),
        )
    }

    suspend fun check(apiKey: String, thought: Thought, answer: String, book: Book): Verdict {
        val system = """
            A reader is recalling, from memory, a thought they kept from a book.
            Compare their answer with the kept thought. Judge the idea, not the wording.
            grade is "GOT_IT" if the core idea is there, "PARTLY" if it is incomplete or blurred,
            "MISSED" if it is absent or wrong.
            note is one short, warm sentence telling them what they caught or missed.
            Reply with JSON only: {"grade": "GOT_IT|PARTLY|MISSED", "note": "..."}
        """.trimIndent()
        val user = buildString {
            appendLine("Book: ${book.title} by ${book.author}")
            if (thought.chapter.isNotBlank()) appendLine("Chapter: ${thought.chapter}")
            if (thought.anchor.isNotBlank()) appendLine("Anchor shown: ${thought.anchor}")
            appendLine("Kept thought: ${thought.text}")
            append("Their answer: $answer")
        }
        val o = parseObject(call(apiKey, system, user))
        val grade = when (o["grade"]?.jsonPrimitive?.content?.uppercase()) {
            "GOT_IT" -> Srs.Grade.GOT_IT
            "MISSED" -> Srs.Grade.MISSED
            else -> Srs.Grade.PARTLY
        }
        return Verdict(grade, o["note"]?.jsonPrimitive?.content.orEmpty())
    }

    private fun parseObject(text: String): JsonObject {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        require(start >= 0 && end > start) { "Unexpected reply from Claude" }
        return json.parseToJsonElement(text.substring(start, end + 1)).jsonObject
    }

    private suspend fun call(apiKey: String, system: String, user: String): String = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("model", MODEL)
            put("max_tokens", 400)
            put("system", system)
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "user")
                    put("content", user)
                }
            }
        }.toString()

        val conn = URL(ENDPOINT).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 15_000
            conn.readTimeout = 45_000
            conn.setRequestProperty("content-type", "application/json")
            conn.setRequestProperty("x-api-key", apiKey.trim())
            conn.setRequestProperty("anthropic-version", "2023-06-01")
            conn.outputStream.use { it.write(body.toByteArray()) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val msg = runCatching {
                    json.parseToJsonElement(text).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
                }.getOrNull()
                error("Claude API error $code${msg?.let { ": $it" } ?: ""}")
            }
            val content = json.parseToJsonElement(text).jsonObject["content"]?.jsonArray
                ?: error("Empty reply from Claude")
            content.mapNotNull { block ->
                val o = block.jsonObject
                if (o["type"]?.jsonPrimitive?.content == "text") o["text"]?.jsonPrimitive?.content else null
            }.joinToString("")
        } finally {
            conn.disconnect()
        }
    }
}
