package com.confluxdata.storyshelf

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable internal fun StoryReader(story: SavedStory, library: FamilyLibrary,
    save: (String, Int) -> Unit, appearance: (Int, String) -> Unit, back: () -> Unit, error: String?,
    listening: ListeningState, audio: NarrationViewModel, narrate: () -> Unit, nextStory: (() -> Unit)?, readerStyle: (String, String) -> Unit, openPlayer: () -> Unit) {
    var offset by rememberSaveable(story.id, story.revision) { mutableIntStateOf(story.position) }
    var history by rememberSaveable(story.id, story.revision) { mutableStateOf(intArrayOf()) }
    var settings by remember { mutableStateOf(false) }
    val dark = library.appearance == "Dark"
    val background = if (dark) Color(0xFF172A2B) else if (library.appearance == "Light") Color.White else Color(0xFFFFF8EE)
    val foreground = if (dark) Color(0xFFEEF1E9) else Color(0xFF243447)
    val measurer = rememberTextMeasurer(cacheSize = 4)
    val density = LocalDensity.current
    Column(Modifier.fillMaxSize().background(background).safeDrawingPadding().padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = back) { Text("Bookshelf", color = foreground) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { settings = !settings }) { Text("Aa", fontSize = 24.sp, color = foreground) }
        }
        Text(story.title, style = MaterialTheme.typography.titleLarge, color = foreground, maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        if (story.machineTranslated) TranslationAttribution(dark)
        error?.let { Text("Reading position couldn't be saved. $it", color = foreground, style = MaterialTheme.typography.bodySmall) }
        if (settings) {
            AlertDialog(onDismissRequest = { settings = false }, title = { Text("Reading appearance") }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ChoiceField("Font", library.readerFont, listOf("Book serif", "Simple sans serif")) { readerStyle(it, library.readerSpacing) }
            ChoiceField("Spacing", library.readerSpacing, listOf("Compact", "Comfortable", "Roomy")) { readerStyle(library.readerFont, it) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { appearance(library.fontSize - 2, library.appearance) }) { Text("A−", color = foreground) }
                OutlinedButton(onClick = { appearance(library.fontSize + 2, library.appearance) }) { Text("A+", color = foreground) }
            }
            ChoiceField("Page appearance", library.appearance, listOf("Light", "Sepia", "Dark")) { appearance(library.fontSize, it) }
            } }, confirmButton = { TextButton(onClick = { settings = false }) { Text("Done") } })
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val width = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
            val height = with(density) { (maxHeight - 56.dp).roundToPx() }.coerceAtLeast(1)
            val style = TextStyle(fontFamily = if (library.readerFont == "Book serif") FontFamily.Serif else FontFamily.SansSerif, fontSize = library.fontSize.sp,
                lineHeight = (library.fontSize * when (library.readerSpacing) { "Compact" -> 1.35f; "Roomy" -> 1.85f; else -> 1.55f }).sp, color = foreground)
            val end = remember(story.id, story.revision, offset, width, height, style, density.fontScale) {
                // Measure only the current page. Bound work even for long drafts and respect actual font scaling.
                var low = 0
                var high = minOf(4000, story.text.length - offset)
                while (low < high) {
                    val mid = (low + high + 1) / 2
                    val result = measurer.measure(story.text.substring(offset, offset + mid), style, constraints = Constraints(maxWidth = width))
                    if (result.size.height <= height) low = mid else high = mid - 1
                }
                var cut = (offset + low.coerceAtLeast(1)).coerceAtMost(story.text.length)
                if (cut < story.text.length && cut > offset + 1) {
                    val whitespace = story.text.lastIndexOfAny(charArrayOf(' ', '\n'), cut - 1)
                    if (whitespace > offset) cut = whitespace + 1
                    if (cut > offset && story.text[cut - 1].isHighSurrogate()) cut--
                }
                cut
            }
            val previous = {
                offset = if (history.isNotEmpty()) history.last() else 0
                if (history.isNotEmpty()) history = history.dropLast(1).toIntArray()
                save(story.id, offset)
            }
            val next = {
                if (end < story.text.length) { history = history + offset; offset = end; save(story.id, offset) }
            }
            Column(Modifier.fillMaxSize().pointerInput(end, offset) {
                var drag = 0f
                detectHorizontalDragGestures(onDragStart = { drag = 0f }, onDragEnd = {
                    if (abs(drag) > 60.dp.toPx()) { if (drag < 0) next() else previous() }
                }, onHorizontalDrag = { change, amount -> change.consume(); drag += amount })
            }) {
                Text(story.text.substring(offset, end).trimEnd(), style = style)
                Spacer(Modifier.weight(1f))
                ReaderControls(previous, next, offset > 0, end < story.text.length, foreground, Modifier)
            }
        }
        Text(if (offset == 0) "${story.language.label} · Start of story" else "${story.language.label} · ${offset * 100 / story.text.length}% read", color = foreground, style = MaterialTheme.typography.bodySmall)
        LinearProgressIndicator(progress = { (offset.toFloat() / story.text.length).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (listening.storyId == story.id && listening.hasAudio) { if (!listening.playing) audio.toggle(); openPlayer() } else narrate()
            }, enabled = listening.connected && !listening.preparing) { Text("Listen") }
            nextStory?.let { TextButton(onClick = it) { Text("Next story") } }
        }
        if (listening.hasAudio || listening.preparing || listening.error != null) Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = openPlayer, modifier = Modifier.weight(1f)) { Text(
                    if (listening.preparing) listening.status else listening.error ?: listening.title,
                    maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                if (listening.hasAudio) TextButton(onClick = audio::toggle) { Text(if (listening.playing) "Pause" else "Play") }
                else if (listening.preparing) TextButton(onClick = audio::cancelPreparation) { Text("Cancel") }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
@Composable private fun ReaderControls(previous: () -> Unit, next: () -> Unit, hasPrevious: Boolean,
    hasNext: Boolean, color: Color, modifier: Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(onClick = previous, enabled = hasPrevious) { Text("Previous", color = if (hasPrevious) color else color.copy(alpha = .35f)) }
        TextButton(onClick = next, enabled = hasNext) { Text(if (hasNext) "Next page" else "The end", color = if (hasNext) color else color.copy(alpha = .35f)) }
    }
}
