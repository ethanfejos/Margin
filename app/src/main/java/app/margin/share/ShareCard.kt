package app.margin.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import app.margin.data.Book
import app.margin.data.Exporter
import app.margin.data.Thought
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Draws a 4:5 dark-green image card for a thought or a finished book and opens the share sheet. */
object ShareCard {
    private const val W = 1080
    private const val H = 1350

    private val bg0 = Color.parseColor("#041A14")
    private val bg1 = Color.parseColor("#0A2A1F")
    private val glow = Color.parseColor("#3B7A55")
    private val textHi = Color.parseColor("#EEF1E8")
    private val textMid = Color.parseColor("#A9B8AE")
    private val textLo = Color.parseColor("#718679")
    private val lime = Color.parseColor("#D7E6A3")

    private val bold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    private val regular = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)

    suspend fun shareThought(context: Context, thought: Thought, book: Book) {
        val cover = loadCover(context, book.coverUrl)
        val bmp = withContext(Dispatchers.Default) { drawThought(thought, book, cover) }
        share(context, bmp, "thought")
    }

    suspend fun shareFinishedBook(context: Context, book: Book, thoughtCount: Int, readingMillis: Long) {
        val cover = loadCover(context, book.coverUrl)
        val bmp = withContext(Dispatchers.Default) { drawFinished(book, thoughtCount, readingMillis, cover) }
        share(context, bmp, "book")
    }

    // ---------- drawing ----------

    private fun drawThought(thought: Thought, book: Book, cover: Bitmap?): Bitmap {
        val bmp = background(glowY = 330f)
        val c = Canvas(bmp)

        drawCover(c, cover, book, RectF(W / 2f - 115f, 100f, W / 2f + 115f, 445f))
        val title = paint(textHi, 38f, bold).apply { textAlign = Paint.Align.CENTER }
        c.drawText(ellipsize(book.title, title, W - 200), W / 2f, 510f, title)

        // Card
        val left = 80f
        val right = W - 80f
        val pad = 56f
        val chapterW = if (thought.chapter.isNotBlank()) 210 else 0
        val innerW = (right - left - 2 * pad).toInt()

        val anchorPaint = paint(textHi, 46f, bold).apply { isUnderlineText = true }
        val anchorLayout = thought.anchor.takeIf { it.isNotBlank() }?.let { layout(it, anchorPaint, innerW - chapterW) }

        val body = paint(textMid, 38f, regular)
        val maxCardH = H - 150f - 570f
        var size = 38f
        var bodyLayout = layout(thought.text, body, innerW)
        fun cardH(): Float = pad * 2 + (anchorLayout?.height?.plus(30) ?: 0) + bodyLayout.height +
            if (anchorLayout == null && chapterW > 0) 110 else 0
        while (cardH() > maxCardH && size > 24f) {
            size -= 2f
            body.textSize = size
            bodyLayout = layout(thought.text, body, innerW)
        }

        val top = 570f
        val bottom = top + cardH()
        val rect = RectF(left, top, right, bottom)
        c.drawRoundRect(rect, 44f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(18, 255, 255, 255) })
        c.drawRoundRect(rect, 44f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(30, 255, 255, 255)
        })

        var y = top + pad
        if (chapterW > 0) {
            val n = Regex("\\d+").find(thought.chapter)?.value
            val label = paint(textLo, 24f, bold).apply { letterSpacing = 0.16f; textAlign = Paint.Align.RIGHT }
            c.drawText("CHAPTER", right - pad, y + 18f, label)
            val num = paint(textMid, if (n != null) 96f else 34f, bold).apply { textAlign = Paint.Align.RIGHT }
            c.drawText(n ?: ellipsize(thought.chapter, num, chapterW), right - pad, y + if (n != null) 110f else 64f, num)
        }
        anchorLayout?.let {
            c.save(); c.translate(left + pad, y); it.draw(c); c.restore()
            y += it.height + 30
        } ?: run { if (chapterW > 0) y += 110 }
        c.save(); c.translate(left + pad, y); bodyLayout.draw(c); c.restore()

        footer(c)
        return bmp
    }

    private fun drawFinished(book: Book, thoughtCount: Int, readingMillis: Long, cover: Bitmap?): Bitmap {
        val bmp = background(glowY = 420f)
        val c = Canvas(bmp)

        drawCover(c, cover, book, RectF(W / 2f - 160f, 130f, W / 2f + 160f, 610f))

        val eyebrow = paint(lime, 30f, bold).apply { letterSpacing = 0.2f; textAlign = Paint.Align.CENTER }
        c.drawText("FINISHED", W / 2f, 700f, eyebrow)

        val titlePaint = paint(textHi, 68f, bold)
        val tl = layout(book.title, titlePaint, W - 200, Layout.Alignment.ALIGN_CENTER)
        c.save(); c.translate(100f, 730f); tl.draw(c); c.restore()
        var y = 730f + tl.height + 60f
        if (book.author.isNotBlank()) {
            val by = paint(textMid, 40f, regular).apply { textAlign = Paint.Align.CENTER }
            c.drawText(ellipsize(book.author, by, W - 200), W / 2f, y, by)
            y += 40f
        }

        val statsY = maxOf(y + 110f, H - 330f)
        val big = paint(textHi, 84f, bold).apply { textAlign = Paint.Align.CENTER }
        val small = paint(textMid, 30f, regular).apply { textAlign = Paint.Align.CENTER }
        c.drawText("$thoughtCount", W * 0.3f, statsY, big)
        c.drawText(if (thoughtCount == 1) "thought kept" else "thoughts kept", W * 0.3f, statsY + 50f, small)
        c.drawText(Exporter.formatMinutes(readingMillis / 60_000), W * 0.7f, statsY, big.apply { textSize = 64f })
        c.drawText("of reading", W * 0.7f, statsY + 50f, small)

        footer(c)
        return bmp
    }

    private fun background(glowY: Float): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, H.toFloat(), intArrayOf(bg1, bg0, bg0), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        })
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), Paint().apply {
            shader = RadialGradient(
                W / 2f, glowY, W * 0.85f,
                intArrayOf(Color.argb(120, Color.red(glow), Color.green(glow), Color.blue(glow)), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP,
            )
        })
        return bmp
    }

    private fun drawCover(c: Canvas, cover: Bitmap?, book: Book, dst: RectF) {
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 0, 0, 0)
        }
        c.drawRoundRect(RectF(dst.left + 6f, dst.top + 14f, dst.right + 6f, dst.bottom + 14f), 14f, 14f, shadow)
        c.save()
        c.clipPath(Path().apply { addRoundRect(dst, 12f, 12f, Path.Direction.CW) })
        if (cover != null) {
            // Centre-crop the cover into the frame.
            val scale = maxOf(dst.width() / cover.width, dst.height() / cover.height)
            val sw = dst.width() / scale
            val sh = dst.height() / scale
            val sx = (cover.width - sw) / 2f
            val sy = (cover.height - sh) / 2f
            c.drawBitmap(cover, Rect(sx.toInt(), sy.toInt(), (sx + sw).toInt(), (sy + sh).toInt()), dst, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            c.drawRect(dst, Paint().apply { color = Color.parseColor("#1E3F2F") })
            val p = paint(textMid, 30f, bold)
            val l = layout(book.title, p, (dst.width() - 40).toInt(), Layout.Alignment.ALIGN_CENTER)
            c.translate(dst.left + 20f, dst.centerY() - l.height / 2f)
            l.draw(c)
        }
        c.restore()
    }

    private fun footer(c: Canvas) {
        val brand = paint(textHi, 34f, bold).apply { textAlign = Paint.Align.RIGHT }
        val site = paint(textLo, 30f, regular).apply { textAlign = Paint.Align.LEFT }
        c.drawText("Margin", W / 2f - 8f, H - 80f, brand)
        c.drawText("kept while reading", W / 2f + 12f, H - 80f, site)
    }

    // ---------- helpers ----------

    private fun paint(color: Int, size: Float, face: Typeface) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        typeface = face
    }

    private fun ellipsize(text: String, paint: TextPaint, width: Int): String =
        TextUtils.ellipsize(text, paint, width.toFloat(), TextUtils.TruncateAt.END).toString()

    private fun layout(
        text: String,
        paint: TextPaint,
        width: Int,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
    ): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(align)
            .setLineSpacing(0f, 1.22f)
            .setIncludePad(false)
            .build()

    private suspend fun loadCover(context: Context, url: String?): Bitmap? {
        if (url == null) return null
        return runCatching {
            val request = ImageRequest.Builder(context).data(url).allowHardware(false).build()
            val result = context.imageLoader.execute(request)
            (result as? SuccessResult)?.drawable?.toBitmap()
        }.getOrNull()
    }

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
        context.startActivity(Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
