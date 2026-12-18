package app.margin

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.margin.data.Repository
import app.margin.ui.Cover
import app.margin.ui.Eyebrow
import app.margin.ui.LimeButton
import app.margin.ui.PlainField
import app.margin.ui.RoundButton
import app.margin.ui.TagHighlight
import app.margin.ui.chapterNumber
import app.margin.ui.normaliseChapter
import app.margin.ui.rememberVoiceInput
import app.margin.ui.theme.Bg0
import app.margin.ui.theme.CardBorder
import app.margin.ui.theme.MarginTheme
import app.margin.ui.theme.TextHi
import app.margin.ui.theme.TextLo
import app.margin.ui.theme.TextMid
import app.margin.ui.theme.ThoughtStyle

/**
 * A small card that slides up over whatever app you're reading in (Perlego, Kindle, a PDF)
 * to keep a thought for the book whose timer is running, then gets out of the way.
 */
class QuickKeepActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        Repository.init(this)
        val d = Repository.current
        val book = (d.activeTimer?.bookId ?: d.books.firstOrNull { it.status == app.margin.data.BookStatus.READING }?.id)
            ?.let { d.book(it) }
        if (book == null) {
            Toast.makeText(this, "Start reading a book in Margin first", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        setContent {
            MarginTheme {
                QuickKeep(book, close = { finish() }, saved = {
                    Toast.makeText(this, "Kept", Toast.LENGTH_SHORT).show()
                    finish()
                })
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun finish() {
        super.finish()
        overridePendingTransition(0, 0)
    }
}

@Composable
private fun QuickKeep(book: app.margin.data.Book, close: () -> Unit, saved: () -> Unit) {
    val lastChapter = remember {
        val last = Repository.current.thoughtsFor(book.id).maxByOrNull { it.createdAt }?.chapter.orEmpty()
        chapterNumber(last) ?: last
    }
    var chapter by remember { mutableStateOf(lastChapter) }
    var anchor by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var shown by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val voice = rememberVoiceInput { spoken -> text = if (text.isBlank()) spoken else text.trimEnd() + " " + spoken }
    LaunchedEffect(Unit) {
        shown = true
        runCatching { focus.requestFocus() }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x66000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = close),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(visible = shown, enter = slideInVertically { it } + fadeIn()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(Color(0xFF0C281E))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(CardBorder),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Cover(book, 28.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Eyebrow("Keep a thought")
                        Text(book.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextHi, maxLines = 1)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Eyebrow("Chapter")
                        PlainField(
                            value = chapter,
                            onValueChange = { chapter = it.take(24) },
                            placeholder = "–",
                            singleLine = true,
                            style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = TextMid, textAlign = TextAlign.End),
                            modifier = Modifier.widthIn(min = 32.dp, max = 120.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    RoundButton(Icons.Filled.Close, "Close", onClick = close, size = 40.dp)
                }
                PlainField(
                    value = anchor,
                    onValueChange = { anchor = it },
                    placeholder = "Name it in a few words",
                    singleLine = true,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextHi,
                        textDecoration = if (anchor.isNotEmpty()) TextDecoration.Underline else TextDecoration.None,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                PlainField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = "What struck you? Use # to tag.",
                    minLines = 3,
                    style = ThoughtStyle.copy(color = TextHi, fontSize = 16.sp, lineHeight = 24.sp),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    visualTransformation = TagHighlight,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RoundButton(Icons.Filled.Mic, "Speak", onClick = voice, size = 44.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Comes back tomorrow.", fontSize = 12.sp, color = TextLo, modifier = Modifier.weight(1f))
                    LimeButton(
                        "Keep",
                        onClick = {
                            Repository.keepThought(book.id, normaliseChapter(chapter), text, anchor)
                            saved()
                        },
                        enabled = text.isNotBlank(),
                        height = 46.dp,
                    )
                }
            }
        }
    }
}
