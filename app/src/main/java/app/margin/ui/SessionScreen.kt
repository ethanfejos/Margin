package app.margin.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.margin.data.Repository
import app.margin.ui.theme.Lime
import app.margin.ui.theme.TextHi
import app.margin.ui.theme.TextMid

/**
 * Full-screen reading session: cover, big running timer, thoughts kept this session,
 * Keep a thought and pause. Opening it starts the timer for that book.
 */
@Composable
fun SessionScreen(bookId: String, back: () -> Unit, keep: () -> Unit, openSettings: () -> Unit) {
    val data by Repository.data.collectAsStateWithLifecycle()
    val book = data.book(bookId)
    LaunchedEffect(book == null) { if (book == null) back() }
    if (book == null) return

    // Time already banked in this sitting while paused; survives rotation.
    var banked by rememberSaveable { mutableLongStateOf(0L) }
    // When this sitting began, for counting thoughts kept during it.
    val sittingStart = rememberSaveable { System.currentTimeMillis() }

    var autoStarted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!autoStarted) {
            autoStarted = true
            if (Repository.current.activeTimer?.bookId != bookId) Repository.startTimer(bookId)
        }
    }

    val timer = data.activeTimer?.takeIf { it.bookId == bookId }
    val now = rememberTicker(timer != null)
    val elapsed = banked + (timer?.let { now - it.startedAt } ?: 0L)
    val sessionStart = minOf(sittingStart, timer?.startedAt ?: sittingStart)
    val keptNow = data.thoughtsFor(bookId).count { it.createdAt >= sessionStart }

    GreenBackground(glowY = 0.42f) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Icons.Filled.KeyboardArrowDown, "Minimise", onClick = back, size = 40.dp)
                Spacer(Modifier.weight(1f))
                GhostButton(
                    "End session",
                    onClick = {
                        Repository.stopTimer()
                        back()
                    },
                    height = 38.dp,
                )
            }

            Spacer(Modifier.weight(1f))
            Cover(book, 150.dp)
            Spacer(Modifier.height(28.dp))
            Text(
                formatDuration(elapsed),
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 72.sp, lineHeight = 76.sp),
                color = TextHi,
            )
            Box(
                Modifier
                    .padding(top = 6.dp)
                    .width(120.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(Lime),
            )
            Spacer(Modifier.height(14.dp))
            if (timer == null) {
                Text("Paused", style = MaterialTheme.typography.labelLarge, color = TextMid)
            } else {
                DotLabel(if (keptNow == 1) "1 thought kept" else "$keptNow thoughts kept")
            }
            Spacer(Modifier.height(8.dp))
            Text(
                book.title,
                style = MaterialTheme.typography.bodyMedium,
                color = TextMid,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.weight(1.3f))

            SoundPicker(data.settings.sound)
            Spacer(Modifier.height(10.dp))
            FocusSwitch(data.settings.focusOn, openSettings)
            Spacer(Modifier.height(16.dp))

            Row(
                Modifier.fillMaxWidth().padding(bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LimeButton("Keep a thought", onClick = keep, trailingPlus = true, modifier = Modifier.weight(1f))
                RoundButton(
                    if (timer != null) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    if (timer != null) "Pause" else "Resume",
                    onClick = {
                        val t = Repository.current.activeTimer
                        if (t != null && t.bookId == bookId) {
                            banked += System.currentTimeMillis() - t.startedAt
                            Repository.stopTimer()
                        } else {
                            Repository.startTimer(bookId)
                        }
                    },
                    size = 52.dp,
                )
            }
        }
    }
}


/** Background sound for the session. It plays only while the timer runs. */
@Composable
private fun SoundPicker(current: app.margin.data.Sound) {
    val options = listOf(
        app.margin.data.Sound.NONE to "Silence",
        app.margin.data.Sound.RAIN to "Rain",
        app.margin.data.Sound.FIRE to "Fireplace",
        app.margin.data.Sound.LIBRARY to "Library",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        options.forEach { (sound, label) ->
            val on = sound == current
            Pill(
                label,
                if (on) app.margin.ui.theme.Lime else androidx.compose.ui.graphics.Color(0x1CFFFFFF),
                if (on) app.margin.ui.theme.OnLime else TextHi,
                onClick = { Repository.setSound(sound) },
            )
        }
    }
}


/** Focus mode on or off for this session, with a nudge to finish setup if Android permissions are missing. */
@Composable
private fun FocusSwitch(on: Boolean, openSettings: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var refresh by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(0) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { refresh++ }
    val ready = androidx.compose.runtime.remember(refresh) {
        app.margin.notify.Focus.hasDndAccess(context) && app.margin.notify.Focus.blockerEnabled(context)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Pill(
            if (on) "Focus on" else "Focus off",
            if (on) app.margin.ui.theme.Lime else androidx.compose.ui.graphics.Color(0x1CFFFFFF),
            if (on) app.margin.ui.theme.OnLime else TextHi,
            onClick = {
                if (!on && Repository.current.settings.allowedApps == null) {
                    Repository.setAllowedApps(app.margin.notify.Focus.suggested)
                }
                Repository.setFocus(!on)
            },
        )
        if (on && !ready) {
            Pill("Finish setup", androidx.compose.ui.graphics.Color(0x1CFFFFFF), app.margin.ui.theme.Lime, onClick = openSettings)
        }
    }
}
