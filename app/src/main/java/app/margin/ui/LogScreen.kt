package app.margin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.margin.data.Repository
import app.margin.data.Stats
import app.margin.ui.theme.Dot
import app.margin.ui.theme.Lime
import app.margin.ui.theme.OnLime
import app.margin.ui.theme.TextHi
import app.margin.ui.theme.TextLo
import app.margin.ui.theme.TextMid
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private fun shade(ms: Long): Color {
    val m = ms / 60_000
    return when {
        m <= 0L -> Color(0x0FFFFFFF)
        m < 20 -> Dot.copy(alpha = 0.28f)
        m < 40 -> Dot.copy(alpha = 0.5f)
        m < 60 -> Dot.copy(alpha = 0.75f)
        else -> Lime
    }
}

@Composable
fun LogScreen(back: () -> Unit) {
    val data by Repository.data.collectAsStateWithLifecycle()
    val now = rememberTicker(data.activeTimer != null)
    val byDay = Stats.byDay(data.sessions, data.activeTimer, now)
    val today = LocalDate.now()
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var selected by remember { mutableStateOf(today) }
    val streak = Stats.streak(byDay, today)
    val last7 = (0..6).sumOf { byDay[today.minusDays(it.toLong())] ?: 0L }
    val monthTotal = (1..month.lengthOfMonth()).sumOf { byDay[month.atDay(it)] ?: 0L }
    val daysSoFar = if (month == YearMonth.from(today)) today.dayOfMonth else month.lengthOfMonth()
    val daysRead = (1..daysSoFar).count { (byDay[month.atDay(it)] ?: 0L) > 0L }
    val monthName = month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())

    GreenBackground(glowY = 0.05f) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp),
        ) {
            RoundButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = back, size = 44.dp, modifier = Modifier.padding(top = 12.dp))
            Eyebrow("Reading log", modifier = Modifier.padding(top = 18.dp))
            Spacer(Modifier.height(8.dp))
            Headline(
                bold = when (streak) { 0 -> "No streak yet"; 1 -> "1-day streak"; else -> "$streak-day streak" },
                light = if (streak > 0) "and counting." else "Read today to start one.",
                accent = if (streak > 0) "counting." else "today",
                size = 32.sp,
            )

            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(Stats.formatMins(last7), "last 7 days", Modifier.weight(1f))
                StatTile(Stats.formatMins(monthTotal), monthName, Modifier.weight(1f))
                StatTile("$daysRead of $daysSoFar", "days read", Modifier.weight(1f))
            }

            Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { month = month.minusMonths(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month", tint = TextMid)
                }
                Text(
                    "$monthName ${month.year}",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextHi,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { if (month < YearMonth.from(today)) month = month.plusMonths(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month", tint = if (month < YearMonth.from(today)) TextMid else TextLo)
                }
            }

            // Weekday header, Monday first
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DayOfWeek.values().forEach { d ->
                    Text(
                        d.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextLo,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            val lead = month.atDay(1).dayOfWeek.value - 1
            val cells = List(lead) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
            Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                cells.chunked(7).forEach { week ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (i in 0 until 7) {
                            val day = week.getOrNull(i)
                            if (day == null) {
                                Spacer(Modifier.weight(1f).height(40.dp))
                            } else {
                                val future = day.isAfter(today)
                                val ms = byDay[day] ?: 0L
                                val bg = if (future) Color.Transparent else shade(ms)
                                val dark = !future && ms >= 45 * 60_000L
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(bg)
                                        .then(if (day == selected) Modifier.border(2.dp, TextHi, RoundedCornerShape(10.dp)) else Modifier)
                                        .then(if (!future) Modifier.clickable { selected = day } else Modifier),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "${day.dayOfMonth}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = when {
                                            future -> TextLo
                                            dark -> OnLime
                                            else -> TextHi
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Less", fontSize = 11.sp, color = TextMid)
                listOf(0L, 10L, 30L, 50L, 70L).forEach { m ->
                    Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(shade(m * 60_000L)))
                }
                Text("More", fontSize = 11.sp, color = TextMid)
            }

            DayCard(selected, byDay[selected] ?: 0L, data.sessions, data.activeTimer, now, today)
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier) {
    GlassCard(modifier, padding = 12.dp) {
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = TextHi, maxLines = 1)
        Text(label, fontSize = 11.sp, color = TextMid, maxLines = 1)
    }
}

@Composable
private fun DayCard(
    day: LocalDate,
    total: Long,
    sessions: List<app.margin.data.ReadingSession>,
    running: app.margin.data.ActiveTimer?,
    now: Long,
    today: LocalDate,
) {
    val data = Repository.current
    val zone = ZoneId.systemDefault()
    val timeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
    val dayFmt = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())
    val list = Stats.sessionsOn(day, sessions).map { Triple(it.bookId, it.start, it.end) } +
        listOfNotNull(running?.takeIf { day == today && Stats.dayOf(it.startedAt) == day }?.let { Triple(it.bookId, it.startedAt, now) })

    GlassCard(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                (if (day == today) "Today, " else "") + day.format(dayFmt),
                style = MaterialTheme.typography.titleSmall,
                color = TextHi,
                modifier = Modifier.weight(1f),
            )
            Text(Stats.formatMins(total), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Lime)
        }
        if (list.isEmpty()) {
            Text("No reading this day.", fontSize = 13.sp, color = TextMid, modifier = Modifier.padding(top = 10.dp))
        }
        list.forEach { (bookId, start, end) ->
            val book = data.book(bookId)
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (book != null) Cover(book, 20.dp) else Spacer(Modifier.width(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(book?.title ?: "Deleted book", fontSize = 13.sp, color = TextHi, maxLines = 1, modifier = Modifier.weight(1f))
                Text(
                    "${Stats.formatMins(end - start)} · ${Instant.ofEpochMilli(start).atZone(zone).toLocalTime().format(timeFmt)}",
                    fontSize = 13.sp,
                    color = TextMid,
                )
            }
        }
    }
}
