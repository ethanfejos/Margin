package app.margin.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.margin.data.AppData
import app.margin.data.Repository
import app.margin.data.Tags
import app.margin.ui.theme.Bg0
import app.margin.ui.theme.Lime
import app.margin.ui.theme.OnLime
import app.margin.ui.theme.TextHi
import app.margin.ui.theme.TextLo
import app.margin.ui.theme.TextMid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

private enum class Kind { TAG, BOOK, THOUGHT }

private class GNode(val key: String, val kind: Kind, val label: String, val ref: String)

private class GraphModel(val nodes: List<GNode>, val edges: List<Pair<Int, Int>>) {
    val neighbours: List<Set<Int>> = run {
        val n = List(nodes.size) { HashSet<Int>() }
        edges.forEach { (a, b) -> n[a].add(b); n[b].add(a) }
        n
    }
}

private val BookColor = Color(0xFFC49A6C)

/** Builds the graph for the chosen filter: thoughts, their tags (with parents), their books, and [[links]]. */
private fun buildGraph(data: AppData, filter: String, focus: String?): GraphModel {
    var thoughts = when {
        filter.startsWith("shelf:") -> {
            val ids = data.shelf(filter.removePrefix("shelf:"))?.bookIds?.toSet() ?: emptySet()
            data.thoughts.filter { it.bookId in ids }
        }
        filter.startsWith("tag:") -> data.thoughts.filter { Tags.has(it, filter.removePrefix("tag:")) }
        else -> data.thoughts
    }
    if (focus != null) {
        val f = data.thoughts.firstOrNull { it.id == focus }
        if (f != null) {
            val tags = Tags.of(f).toSet()
            val near = Tags.linked(f, data.thoughts) +
                data.thoughts.filter { o -> o.id != f.id && Tags.of(o).any { it in tags } }.take(30)
            thoughts = (listOf(f) + near).distinctBy { it.id }
        }
    }
    val nodes = ArrayList<GNode>()
    val index = HashMap<String, Int>()
    val edges = HashSet<Pair<Int, Int>>()
    fun node(key: String, kind: Kind, label: String, ref: String): Int =
        index.getOrPut(key) { nodes.add(GNode(key, kind, label, ref)); nodes.size - 1 }
    fun edge(a: Int, b: Int) { if (a != b) edges.add(if (a < b) a to b else b to a) }

    for (t in thoughts) {
        val ti = node("t:${t.id}", Kind.THOUGHT, t.anchor.ifBlank { t.text.take(40) }, t.id)
        data.book(t.bookId)?.let { b -> edge(ti, node("b:${b.id}", Kind.BOOK, b.title, b.id)) }
        for (tag in Tags.of(t)) {
            var child = node("g:$tag", Kind.TAG, "#$tag", tag)
            edge(ti, child)
            var path = tag
            while (path.contains('/')) {
                path = path.substringBeforeLast('/')
                val parent = node("g:$path", Kind.TAG, "#$path", path)
                edge(child, parent)
                child = parent
            }
        }
    }
    for (t in thoughts) {
        val ti = index["t:${t.id}"] ?: continue
        for (name in Tags.links(t)) {
            val other = Tags.resolve(name, data.thoughts) ?: continue
            index["t:${other.id}"]?.let { edge(ti, it) }
        }
    }
    return GraphModel(nodes, edges.toList())
}

/** Force-directed layout (Fruchterman-Reingold). Returns x,y pairs. */
private fun layoutGraph(model: GraphModel, iterations: Int = 320): FloatArray {
    val n = model.nodes.size
    val pos = FloatArray(n * 2)
    if (n == 0) return pos
    val radius = 60f * sqrt(n.toFloat())
    model.nodes.forEachIndexed { i, node ->
        val h = node.key.hashCode()
        pos[2 * i] = ((h and 0xffff) / 65535f * 2f - 1f) * radius
        pos[2 * i + 1] = (((h ushr 16) and 0xffff) / 65535f * 2f - 1f) * radius
    }
    val k = radius * 2f / sqrt(n.toFloat()) * 0.9f
    var temp = radius / 4f
    val disp = FloatArray(n * 2)
    repeat(iterations) {
        java.util.Arrays.fill(disp, 0f)
        for (i in 0 until n) {
            for (j in i + 1 until n) {
                var dx = pos[2 * i] - pos[2 * j]
                var dy = pos[2 * i + 1] - pos[2 * j + 1]
                var d2 = dx * dx + dy * dy
                if (d2 < 0.01f) { dx = 0.1f; dy = 0.1f; d2 = 0.02f }
                val f = k * k / d2
                disp[2 * i] += dx * f; disp[2 * i + 1] += dy * f
                disp[2 * j] -= dx * f; disp[2 * j + 1] -= dy * f
            }
        }
        for ((a, b) in model.edges) {
            val dx = pos[2 * a] - pos[2 * b]
            val dy = pos[2 * a + 1] - pos[2 * b + 1]
            val d = sqrt(dx * dx + dy * dy).coerceAtLeast(0.1f)
            val f = d / k
            disp[2 * a] -= dx * f; disp[2 * a + 1] -= dy * f
            disp[2 * b] += dx * f; disp[2 * b + 1] += dy * f
        }
        for (i in 0 until n) {
            disp[2 * i] -= pos[2 * i] * 0.02f
            disp[2 * i + 1] -= pos[2 * i + 1] * 0.02f
            val dl = sqrt(disp[2 * i] * disp[2 * i] + disp[2 * i + 1] * disp[2 * i + 1]).coerceAtLeast(0.01f)
            val step = minOf(dl, temp)
            pos[2 * i] += disp[2 * i] / dl * step
            pos[2 * i + 1] += disp[2 * i + 1] / dl * step
        }
        temp = (temp * 0.985f).coerceAtLeast(1f)
    }
    return pos
}

@OptIn(ExperimentalTextApi::class, ExperimentalLayoutApi::class)
@Composable
fun GraphScreen(initialTag: String?, back: () -> Unit, openBook: (String) -> Unit, openTag: (String) -> Unit) {
    val data by Repository.data.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(if (initialTag.isNullOrBlank()) "all" else "tag:$initialTag") }
    var focus by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedKey by rememberSaveable { mutableStateOf<String?>(null) }
    val model = remember(data.thoughts, data.books, data.shelves, filter, focus) { buildGraph(data, filter, focus) }
    var positions by remember(model) { mutableStateOf<FloatArray?>(null) }
    LaunchedEffect(model) { positions = withContext(Dispatchers.Default) { layoutGraph(model) } }

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember(model) { mutableFloatStateOf(1f) }
    var tx by remember(model) { mutableFloatStateOf(0f) }
    var ty by remember(model) { mutableFloatStateOf(0f) }
    var fitted by remember(model) { mutableStateOf(false) }
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()

    fun fit() {
        val p = positions ?: return
        if (canvasSize == IntSize.Zero || p.isEmpty()) return
        var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE; var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        for (i in 0 until p.size / 2) {
            minX = minOf(minX, p[2 * i]); maxX = maxOf(maxX, p[2 * i])
            minY = minOf(minY, p[2 * i + 1]); maxY = maxOf(maxY, p[2 * i + 1])
        }
        val pad = with(density) { 48.dp.toPx() }
        val s = minOf(
            (canvasSize.width - pad * 2) / (maxX - minX).coerceAtLeast(1f),
            (canvasSize.height - pad * 2) / (maxY - minY).coerceAtLeast(1f),
        ).coerceIn(0.15f, 3f)
        scale = s
        tx = canvasSize.width / 2f - (minX + maxX) / 2f * s
        ty = canvasSize.height / 2f - (minY + maxY) / 2f * s
        fitted = true
    }
    LaunchedEffect(positions, canvasSize) { if (!fitted) fit() }

    val selectedIndex = model.nodes.indexOfFirst { it.key == selectedKey }.takeIf { it >= 0 }
    val near = selectedIndex?.let { model.neighbours[it] } ?: emptySet()
    val topTags = Tags.counts(data.thoughts).entries.filter { !it.key.contains('/') }.sortedByDescending { it.value }.take(8).map { it.key }
    val filters = listOf("all" to "All") +
        data.shelves.map { "shelf:${it.id}" to it.name } +
        topTags.map { "tag:$it" to "#$it" } +
        (if (filter.startsWith("tag:") && filter.removePrefix("tag:") !in topTags) listOf(filter to "#${filter.removePrefix("tag:")}") else emptyList())

    GreenBackground(glowY = 0.45f) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = back, size = 44.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Eyebrow("Graph")
                    val thoughtCount = model.nodes.count { it.kind == Kind.THOUGHT }
                    Text(
                        "$thoughtCount ${if (thoughtCount == 1) "thought" else "thoughts"}, ${model.edges.size} connections",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextHi,
                    )
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 12.dp),
            ) {
                items(filters, key = { it.first }) { (key, label) ->
                    val on = key == filter && focus == null
                    Pill(
                        label,
                        if (on) Lime else Color(0x1CFFFFFF),
                        if (on) OnLime else TextHi,
                        onClick = {
                            filter = key
                            focus = null
                            selectedKey = null
                        },
                    )
                }
            }

            Box(Modifier.fillMaxWidth().weight(1f)) {
                if (model.nodes.isEmpty()) {
                    Text(
                        "Keep a few thoughts and tag them with #, or link them with [[ ]], and they'll connect here.",
                        color = TextMid,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.align(Alignment.Center).padding(32.dp),
                    )
                } else if (positions == null) {
                    CircularProgressIndicator(color = Lime, modifier = Modifier.align(Alignment.Center))
                }
                val p = positions
                if (p != null && model.nodes.isNotEmpty()) {
                    Canvas(
                        Modifier
                            .fillMaxSize()
                            .onSizeChanged { canvasSize = it }
                            .pointerInput(model) {
                                detectTransformGestures { centroid, pan, zoom, _ ->
                                    val newScale = (scale * zoom).coerceIn(0.1f, 6f)
                                    val f = newScale / scale
                                    tx = (tx - centroid.x) * f + centroid.x + pan.x
                                    ty = (ty - centroid.y) * f + centroid.y + pan.y
                                    scale = newScale
                                }
                            }
                            .pointerInput(model, p) {
                                detectTapGestures { tap ->
                                    var best = -1
                                    var bestD = (28.dp.toPx()).let { it * it }
                                    for (i in model.nodes.indices) {
                                        val dx = tx + p[2 * i] * scale - tap.x
                                        val dy = ty + p[2 * i + 1] * scale - tap.y
                                        val d = dx * dx + dy * dy
                                        if (d < bestD) { bestD = d; best = i }
                                    }
                                    selectedKey = if (best >= 0) model.nodes[best].key else null
                                }
                            },
                    ) {
                        fun at(i: Int) = Offset(tx + p[2 * i] * scale, ty + p[2 * i + 1] * scale)
                        val thin = 1.dp.toPx()
                        for ((a, b) in model.edges) {
                            val hot = selectedIndex != null && (a == selectedIndex || b == selectedIndex)
                            drawLine(
                                if (hot) Lime.copy(alpha = 0.85f) else TextMid.copy(alpha = 0.22f),
                                at(a), at(b),
                                strokeWidth = if (hot) thin * 2 else thin,
                            )
                        }
                        val dim = selectedIndex != null
                        model.nodes.forEachIndexed { i, node ->
                            val c = at(i)
                            val faded = dim && i != selectedIndex && i !in near
                            val alpha = if (faded) 0.35f else 1f
                            when (node.kind) {
                                Kind.TAG -> {
                                    drawCircle(Bg0, radius = 10.dp.toPx(), center = c)
                                    drawCircle(Lime.copy(alpha = alpha), radius = 7.dp.toPx(), center = c)
                                }
                                Kind.BOOK -> {
                                    val s = 12.dp.toPx()
                                    drawRoundRect(
                                        BookColor.copy(alpha = alpha),
                                        topLeft = Offset(c.x - s / 2, c.y - s / 2),
                                        size = Size(s, s),
                                        cornerRadius = CornerRadius(3.dp.toPx()),
                                    )
                                }
                                Kind.THOUGHT -> drawCircle(TextMid.copy(alpha = 0.9f * alpha), radius = 4.dp.toPx(), center = c)
                            }
                            if (i == selectedIndex) {
                                drawCircle(Lime.copy(alpha = 0.35f), radius = 14.dp.toPx(), center = c)
                                drawCircle(TextHi, radius = 7.dp.toPx(), center = c)
                            }
                            val showLabel = i == selectedIndex ||
                                (node.kind == Kind.TAG && scale > 0.25f) ||
                                (node.kind == Kind.BOOK && scale > 0.6f) ||
                                (node.kind == Kind.THOUGHT && (scale > 1.6f || i in near))
                            if (showLabel) {
                                val style = TextStyle(
                                    color = when (node.kind) {
                                        Kind.TAG -> Lime
                                        Kind.BOOK -> Color(0xFFD9C2A5)
                                        Kind.THOUGHT -> TextHi
                                    }.copy(alpha = alpha),
                                    fontSize = if (i == selectedIndex) 12.sp else 11.sp,
                                    fontWeight = if (node.kind == Kind.THOUGHT && i != selectedIndex) FontWeight.Normal else FontWeight.SemiBold,
                                )
                                val r = measurer.measure(node.label.take(36), style, maxLines = 1)
                                drawText(r, topLeft = Offset(c.x - r.size.width / 2f, c.y + 11.dp.toPx()))
                            }
                        }
                    }
                    Column(
                        Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RoundButton(Icons.Filled.Add, "Zoom in", onClick = {
                            val cx = canvasSize.width / 2f; val cy = canvasSize.height / 2f
                            tx = (tx - cx) * 1.4f + cx; ty = (ty - cy) * 1.4f + cy; scale *= 1.4f
                        }, size = 44.dp)
                        RoundButton(Icons.Filled.Remove, "Zoom out", onClick = {
                            val cx = canvasSize.width / 2f; val cy = canvasSize.height / 2f
                            tx = (tx - cx) / 1.4f + cx; ty = (ty - cy) / 1.4f + cy; scale /= 1.4f
                        }, size = 44.dp)
                        RoundButton(Icons.Filled.CenterFocusStrong, "Fit to screen", onClick = { fit() }, size = 44.dp)
                    }
                    Column(Modifier.align(Alignment.BottomStart).padding(start = 22.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LegendRow(Lime, true, "Tag")
                        LegendRow(BookColor, false, "Book")
                        LegendRow(TextMid, true, "Thought")
                    }
                }
            }

            val sel = selectedIndex?.let { model.nodes[it] }
            if (sel != null) {
                SelectedCard(sel, near.size, data, focus, openBook, openTag) {
                    focus = if (focus == sel.ref) null else sel.ref
                }
            }
        }
    }
}

@Composable
private fun LegendRow(color: Color, round: Boolean, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(if (round) CircleShape else RoundedCornerShape(2.dp)).background(color))
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 11.sp, color = TextMid)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedCard(
    node: GNode,
    links: Int,
    data: AppData,
    focus: String?,
    openBook: (String) -> Unit,
    openTag: (String) -> Unit,
    toggleFocus: () -> Unit,
) {
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp)) {
        when (node.kind) {
            Kind.THOUGHT -> {
                val t = data.thoughts.firstOrNull { it.id == node.ref } ?: return@GlassCard
                val book = data.book(t.bookId)
                Row(verticalAlignment = Alignment.Top) {
                    if (t.anchor.isNotBlank()) AnchorTitle(t.anchor, modifier = Modifier.weight(1f))
                    else Text(t.text, color = TextHi, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(if (links == 1) "1 link" else "$links links", fontSize = 12.sp, color = TextMid)
                }
                FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Tags.of(t).forEach { TagChip(it) { openTag(it) } }
                }
                if (book != null) Text(book.title, fontSize = 12.sp, color = TextMid, modifier = Modifier.padding(top = 6.dp))
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LimeButton("Open thought", onClick = { openBook(t.bookId) }, height = 44.dp)
                    GhostButton(if (focus == t.id) "Show everything" else "Show only its links", onClick = toggleFocus, height = 44.dp)
                }
            }
            Kind.TAG -> {
                Text(node.label, style = MaterialTheme.typography.titleMedium, color = Lime)
                val n = data.thoughts.count { Tags.has(it, node.ref) }
                Text(if (n == 1) "1 thought" else "$n thoughts", fontSize = 12.sp, color = TextMid)
                LimeButton("Open tag", onClick = { openTag(node.ref) }, height = 44.dp, modifier = Modifier.padding(top = 12.dp))
            }
            Kind.BOOK -> {
                val b = data.book(node.ref) ?: return@GlassCard
                Text(b.title, style = MaterialTheme.typography.titleMedium, color = TextHi)
                if (b.author.isNotBlank()) Text(b.author, fontSize = 12.sp, color = TextMid)
                LimeButton("Open book", onClick = { openBook(b.id) }, height = 44.dp, modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}
