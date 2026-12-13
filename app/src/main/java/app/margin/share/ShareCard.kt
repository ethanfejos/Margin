package app.margin.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import app.margin.data.Book
import app.margin.data.Exporter
import app.margin.data.Thought
import java.io.File

/** Draws a 4:5 image card for a thought or a finished book and opens the share sheet. */
object ShareCard {
    private const val W = 1080
    private const val H = 1350
    private const val PAD = 110

    private val paper = Color.parseColor("#F6F1E7")
    private val ink = Color.parseColor("#2B2620")
    private val muted = Color.parseColor("#7A6F62")
    private val accent = Color.parseColor("#9A4A2F")

    fun shareThought(context: Context, thought: Thought, book: Book) {
        val bmp = base()
        val c = Canvas(bmp)

        val quoteMark = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 220f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        c.drawText("“", PAD.toFloat() - 10f, 330f, quoteMark)

        val body = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            typeface = Typeface.SERIF
        }
        // Shrink the text until it fits the space between the quote mark and the footer.
        val maxHeight = H - 380 - 330
        var size = 64f
        body.textSize = size
        var textLayout = layout(thought.text, body, W - 2 * PAD)
        while (textLayout.height > maxHeight && size > 30f) {
            size -= 4f
            body.textSize = size
            textLayout = layout(thought.text, body, W - 2 * PAD)
        }
        c.save()
        c.translate(PAD.toFloat(), 360f)
        textLayout.draw(c)
        c.restore()

        val chapter = thought.chapter.takeIf { it.isNotBlank() }?.let { "  ·  $it" }.orEmpty()
        footer(c, book.title, book.author + chapter)
        share(context, bmp, "thought")
    }

    fun shareFinishedBook(context: Context, book: Book, thoughtCount: Int, readingMillis: Long) {
        val bmp = base()
        val c = Canvas(bmp)

        val label = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 40f
            letterSpacing = 0.18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        c.drawText("FINISHED", PAD.toFloat(), 260f, label)

        val title = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 96f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val tl = layout(book.title, title, W - 2 * PAD)
        c.save()
        c.translate(PAD.toFloat(), 300f)
        tl.draw(c)
        c.restore()

        val by = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 48f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
        }
        val byY = 300f + tl.height + 80f
        if (book.author.isNotBlank()) c.drawText(book.author, PAD.toFloat(), byY, by)

        val stat = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 120f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val statLabel = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 38f
            typeface = Typeface.SANS_SERIF
        }
        val statsY = H - 420f
        c.drawText("$thoughtCount", PAD.toFloat(), statsY, stat)
        c.drawText(if (thoughtCount == 1) "thought kept" else "thoughts kept", PAD.toFloat(), statsY + 60f, statLabel)
        val mins = readingMillis / 60_000
        c.drawText(Exporter.formatMinutes(mins), W / 2f, statsY, stat.apply { textSize = 80f })
        c.drawText("reading time", W / 2f, statsY + 60f, statLabel)

        footer(c, null, null)
        share(context, bmp, "book")
    }

    private fun base(): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(paper)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.parseColor("#D9CFBF")
        }
        c.drawRoundRect(RectF(40f, 40f, W - 40f, H - 40f), 36f, 36f, border)
        return bmp
    }

    private fun footer(c: Canvas, title: String?, sub: String?) {
        val rule = Paint().apply { color = accent; strokeWidth = 4f }
        c.drawLine(PAD.toFloat(), H - 300f, PAD + 90f, H - 300f, rule)
        if (title != null) {
            val t = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = 44f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            c.drawText(ellipsize(title, t, W - 2 * PAD), PAD.toFloat(), H - 225f, t)
        }
        if (!sub.isNullOrBlank()) {
            val s = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = 36f
                typeface = Typeface.SANS_SERIF
            }
            c.drawText(ellipsize(sub, s, W - 2 * PAD), PAD.toFloat(), H - 170f, s)
        }
        val brand = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 30f
            letterSpacing = 0.12f
            typeface = Typeface.SANS_SERIF
        }
        c.drawText("KEPT IN MARGIN", PAD.toFloat(), H - 95f, brand)
    }

    private fun ellipsize(text: String, paint: TextPaint, width: Int): String =
        android.text.TextUtils.ellipsize(text, paint, width.toFloat(), android.text.TextUtils.TruncateAt.END).toString()

    private fun layout(text: String, paint: TextPaint, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.25f)
            .setIncludePad(false)
            .build()

    private fun share(context: Context, bmp: Bitmap, kind: String) {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "margin-$kind.png")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
