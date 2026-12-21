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

private val Paper = Color(0xFFFAF6ED)
private val Green = Color(0xFF24483F)
private val Ink = Color(0xFF2E3029)

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable fun FamilyApp(family: FamilyViewModel, lab: StoryLabViewModel, narration: NarrationViewModel) {
    val state by family.state.collectAsState()
    val labState by lab.state.collectAsState()
    val listening by narration.state.collectAsState()
    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) lab.selectedModelFile(uri, false)
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) lab.selectedModelFile(uri, true)
    }
    val pick = { modelPicker.launch(arrayOf("*/*")) }
    val folder = { folderPicker.launch(null) }
    var page by rememberSaveable { mutableStateOf("profiles") }
    var gate by remember { mutableStateOf(false) }
    var changePin by remember { mutableStateOf(false) }
    var storyId by rememberSaveable { mutableStateOf<String?>(null) }
    var readingGroup by rememberSaveable { mutableStateOf<String?>(null) }
    var readingEntry by rememberSaveable { mutableStateOf<String?>(null) }
    val parentPage = page in listOf("manage", "create", "import", "review", "settings")
    LaunchedEffect(state.parent) {
        if (state.parent) { lab.confirmParent(); gate = false }
        else { lab.lockParent(); if (parentPage) page = "profiles" }
    }
    val colors = remember { lightColorScheme(primary = Green, onPrimary = Color.White,
        background = Paper, surface = Paper, onSurface = Ink, onBackground = Ink,
        surfaceContainerLow = Color(0xFFFFFBF3), secondaryContainer = Color(0xFFEDE3CB)) }
    val typography = remember { Typography(
        headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 32.sp, lineHeight = 38.sp),
        headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontSize = 27.sp, lineHeight = 33.sp),
        titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 23.sp, lineHeight = 29.sp)) }
    MaterialTheme(colorScheme = colors, typography = typography) {
        Surface(Modifier.fillMaxSize()) {
            if (state.loading) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            else if (!state.ready) Column(Modifier.safeDrawingPadding().padding(24.dp)) {
                Text(state.error ?: "Library unavailable")
                Button(onClick = family::reload) { Text("Retry opening library") }
            }
            else if (!state.pinSet) PinScreen(state, setup = true, change = false, submit = { p, c -> family.unlock(p, c) })
            else if (gate || changePin) PinScreen(state, setup = changePin, change = changePin,
                submit = { p, c -> family.unlock(p, c, changePin) }, cancel = {
                    gate = false; changePin = false; family.clearError()
                }, completed = { changePin = false })
            else {
                val selected = state.library.profiles.firstOrNull { it.id == state.selectedProfile }
                val readStory = state.library.shelf(state.selectedProfile ?: "").firstOrNull { it.id == storyId }
                val openEntry: (String, StoryEntry, SavedStory) -> Unit = { group, entry, story ->
                    readingGroup = group; readingEntry = entry.id; storyId = story.id
                    family.readingGroup(group, entry.id); page = "reader"
                }
                val next = readingGroup?.let { group -> state.library.resolve(group)
                    .dropWhile { it.first.id != readingEntry }.drop(1).firstOrNull() }
                BackHandler(page != "profiles") {
                    if (!labState.busy && !state.saving) page = when (page) {
                        "reader" -> if (readingGroup != null) "groups" else "shelf"
                        "import" -> "shelf"
                        else -> "profiles"
                    }
                }
                if (page == "reader" && readStory != null) StoryReader(readStory, state.library,
                    family::progress, family::appearance, { page = if (readingGroup != null) "groups" else "shelf" }, state.error,
                    listening, narration, { narration.narrate(state.library, readStory.profileId, readStory) },
                    if (next == null) null else { { readingGroup?.let { group -> openEntry(group, next.first, next.second) } } })
                else Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 20.dp)) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("StoryShelf", style = MaterialTheme.typography.headlineMedium, color = Green, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            if (state.parent) { family.lock(); lab.lockParent(); page = "profiles" }
                            else gate = true
                        }, enabled = !labState.busy && !state.saving) { Text(if (state.parent) "Lock parent" else "Parent") }
                    }
                    if (state.parent) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { page = "manage" }, enabled = !labState.busy) { Text("Profiles") }
                        TextButton(onClick = { page = "review" }, enabled = !labState.busy) { Text("Review") }
                        TextButton(onClick = { page = "settings" }, enabled = !labState.busy) { Text("Settings") }
                    }
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp)) }
                    if (state.saving) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (state.parent && labState.busy && page !in listOf("create", "settings")) {
                        Text(labState.status)
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        TextButton(onClick = lab::cancel) { Text("Cancel model task") }
                    }
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(remember(page) { ScrollState(0) }),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        when {
                            page == "settings" && state.parent -> {
                                Heading("Parent settings", "A little care behind every story")
                                PaperCard("Storage") {
                                    Text("This device", style = MaterialTheme.typography.titleMedium)
                                    Text("Stories and settings save automatically. No folder selection needed.")
                                    Text("Google Drive connection is coming in a later update.", style = MaterialTheme.typography.bodySmall)
                                }
                                ParentLab(labState, lab, true, {}, {}, false, pick, folder)
                                PaperCard("Offline narration") {
                                    Text("Narrate uses an installed offline English voice. Missing voices never switch to a cloud voice.")
                                    Text("Add offline voice data in Android text-to-speech settings, then return here.", style = MaterialTheme.typography.bodySmall)
                                    OutlinedButton(onClick = { narration.clearCache(state.parent) }, enabled = !listening.preparing) { Text("Clear cached narration") }
                                }
                                PaperCard("Family") {
                                    Text("${state.library.profiles.size} of 3 profiles")
                                    OutlinedButton(onClick = { changePin = true }) { Text("Change parent PIN") }
                                }
                            }
                            page == "create" && state.parent && selected != null -> {
                                Heading("A new little adventure", "For ${selected.name} · Parent mode")
                                ParentLab(labState, lab, false, { page = "settings" }, { draft ->
                                    family.saveDraft(selected.id, draft) { lab.clearDraft(); if (family.state.value.parent) page = "review" }
                                }, !state.saving, pick, folder)
                            }
                            page == "review" && state.parent -> ReviewScreen(state, family)
                            page == "import" && state.parent && selected != null -> {
                                Heading("Import a story", "For ${selected.name} · Parent mode")
                                StoryImportScreen(state.saving, { title, body, confirmed ->
                                    family.importStory(selected.id, title, body, confirmed) {
                                        if (family.state.value.parent) page = "review"
                                    }
                                }, { page = "shelf" })
                            }
                            page == "manage" && state.parent -> ManageProfiles(state, family)
                            page == "groups" && selected != null -> {
                                TextButton(onClick = { page = "shelf" }) { Text("Back to bookshelf") }
                                GroupScreen(state, selected, family, narration, listening, openEntry)
                            }
                            page == "shelf" && selected != null -> {
                                Heading("A little adventure awaits", "${selected.name}'s bookshelf")
                                StoryBanner()
                                TextButton(onClick = { page = "profiles" }) { Text("Switch profile") }
                                OutlinedButton(onClick = { page = "groups" }) { Text("Collections & playlists") }
                                val stories = state.library.shelf(selected.id)
                                if (stories.isEmpty()) PaperCard("Your bookshelf is waiting") {
                                    Text("Stories will appear here after a parent approves them.")
                                }
                                stories.forEach { story ->
                                    PaperCard(story.title) {
                                        Text("English · ${if (story.position > 0) "Continue reading" else "Ready to read"}")
                                        if (story.position > 0) LinearProgressIndicator(progress = { story.position.toFloat() / story.text.length }, modifier = Modifier.fillMaxWidth())
                                        Button(onClick = { readingGroup = null; readingEntry = null; storyId = story.id; page = "reader" }, modifier = Modifier.fillMaxWidth()) { Text(if (story.position > 0) "Continue" else "Read story") }
                                        OutlinedButton(onClick = { narration.narrate(state.library, selected.id, story) }, enabled = listening.connected && !listening.preparing && !state.saving) { Text("Narrate") }
                                    }
                                }
                                if (state.parent) {
                                    Button(onClick = { page = "create" }, enabled = !labState.busy) { Text("Create a story") }
                                    OutlinedButton(onClick = { family.clearError(); page = "import" }, enabled = !labState.busy && !state.saving) { Text("Import story · paste text") }
                                }
                            }
                            else -> {
                                Heading("Who's ready for a story?", "Choose your bookshelf")
                                StoryBanner()
                                if (state.library.profiles.isEmpty()) PaperCard("Welcome to your family library") {
                                    Text("Add a nickname to create the first bookshelf.")
                                    Button(onClick = { if (state.parent) page = "manage" else gate = true }) { Text("Add a profile") }
                                }
                                state.library.profiles.forEach { profile ->
                                    PaperCard("${avatar(profile.avatar)}  ${profile.name}") {
                                        Button(onClick = { narration.stop(); readingGroup = null; readingEntry = null; family.selectProfile(profile.id); page = "shelf" }, modifier = Modifier.fillMaxWidth()) { Text("Open bookshelf") }
                                    }
                                }
                                Text("${state.library.profiles.size} of 3 profiles", style = MaterialTheme.typography.bodySmall)
                                if (state.parent) OutlinedButton(onClick = { page = "manage" }) { Text("Manage profiles") }
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                    ListeningControls(listening, narration)
                }
            }
        }
    }
}

@Composable private fun Heading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge)
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable private fun StoryBanner() {
    Image(painterResource(R.drawable.story_banner), contentDescription = null,
        contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(140.dp))
}
@Composable private fun PaperCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBF3))) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge); content()
        }
    }
}
private fun avatar(index: Int) = listOf("Fox", "Bear", "Owl")[index.coerceIn(0, 2)]

@Composable private fun PinScreen(state: FamilyState, setup: Boolean, change: Boolean,
    submit: (String, String?) -> Unit, cancel: (() -> Unit)? = null, completed: () -> Unit = {}) {
    // PINs deliberately never enter rememberSaveable or library state.
    var value by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }
    LaunchedEffect(state.saving) { if (submitted && !state.saving && state.error == null) completed() }
    BackHandler(cancel != null) { if (!state.saving) cancel?.invoke() }
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Heading(if (setup) "Welcome to StoryShelf" else "Parent access", if (change) "Choose a new parent PIN" else "A world of stories, kept by you")
        StoryBanner()
        Text(if (setup) "Set your parent PIN" else "Enter your parent PIN", style = MaterialTheme.typography.titleLarge)
        Text("Use this PIN for profiles, drafts and parent settings.")
        PinField("PIN · 4–8 digits", value, { value = it }, !state.saving)
        if (setup) PinField("Confirm PIN", confirm, { confirm = it }, !state.saving)
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (state.saving) CircularProgressIndicator()
        Button(onClick = { submitted = true; submit(value, if (setup) confirm else null); value = ""; confirm = "" },
            enabled = !state.saving && value.length in 4..8 && (!setup || confirm.length in 4..8), modifier = Modifier.fillMaxWidth()) {
            Text(if (setup) "Save PIN and continue" else "Open parent mode")
        }
        if (setup && !change) Text("Stories and settings save on this device automatically. Google Drive connection will follow in a later update.")
        if (!setup) Text("PIN recovery isn't available in this first version. Your existing library will not be reset after a failed attempt.", style = MaterialTheme.typography.bodySmall)
        cancel?.let { TextButton(onClick = it, enabled = !state.saving) { Text("Back") } }
    }
}
@Composable private fun PinField(label: String, value: String, change: (String) -> Unit, enabled: Boolean) {
    OutlinedTextField(value, { change(it.filter { c -> c in '0'..'9' }.take(8)) }, label = { Text(label) },
        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        singleLine = true, enabled = enabled, modifier = Modifier.fillMaxWidth())
}

@Composable private fun ManageProfiles(state: FamilyState, family: FamilyViewModel) {
    var name by remember { mutableStateOf("") }
    var animal by remember { mutableIntStateOf(0) }
    Heading("Your family", "Up to three little bookshelves")
    state.library.profiles.forEach { profile -> PaperCard("${avatar(profile.avatar)} · ${profile.name}") {
        Text("${state.library.shelf(profile.id).size} approved stories")
    } }
    if (state.library.profiles.size < 3) PaperCard("Add a profile") {
        OutlinedTextField(name, { name = it.take(24) }, label = { Text("Fictional nickname") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { (0..2).forEach { i ->
            FilterChip(selected = animal == i, onClick = { animal = i }, label = { Text(avatar(i)) })
        } }
        Button(onClick = { family.addProfile(name, animal); name = "" }, enabled = name.isNotBlank() && !state.saving) { Text("Create bookshelf") }
    } else Text("All three profiles are in use.")
}

@Composable private fun ReviewScreen(state: FamilyState, family: FamilyViewModel) {
    var editing by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf<String?>(null) }
    Heading("Parent review", "Read every draft before sharing")
    if (state.library.stories.isEmpty()) Text("No saved drafts yet. Open a profile's bookshelf to create one.")
    state.library.stories.asReversed().forEach { story ->
        PaperCard(story.title) {
            Text("${state.library.profiles.first { it.id == story.profileId }.name} · Revision ${story.revision} · ${if (story.approved) "Approved" else "Parent-only draft"}")
            Text(if (story.source == StorySource.PASTED) "Imported text · English" else "Generated locally · English", style = MaterialTheme.typography.bodySmall)
            if (!story.complete) Text("Unfinished draft: regenerate a complete story before approval.")
            if (editing == story.id) {
                OutlinedTextField(title, { title = it.take(100) }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(text, { text = it.take(1_000_000) }, label = { Text("Story") }, minLines = 6, maxLines = 12, modifier = Modifier.fillMaxWidth())
                Button(onClick = { family.edit(story.id, title, text) { editing = null } }, enabled = !state.saving && title.isNotBlank() && text.isNotBlank()) { Text("Save · review again") }
                TextButton(onClick = { editing = null }) { Text("Cancel edit") }
            } else {
                // Bound the review surface without dropping any of the text.
                val chunks = remember(story.text) { story.text.chunked(3000) }
                LazyColumn(Modifier.fillMaxWidth().height(320.dp)) { items(chunks) { Text(it) } }
                if (!story.approved) Button(onClick = { family.approve(story.id) }, enabled = !state.saving && story.complete) { Text("Approve for bookshelf") }
                OutlinedButton(onClick = { editing = story.id; title = story.title; text = story.text }, enabled = !state.saving) { Text("Edit story") }
                TextButton(onClick = { deleting = story.id }, enabled = !state.saving) { Text("Reject / delete") }
            }
        }
    }
    if (deleting != null) AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Delete this story?") },
        text = { Text("This removes the saved story and its reading position from this device.") },
        confirmButton = { TextButton(onClick = { deleting?.let(family::delete); deleting = null }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { deleting = null }) { Text("Keep story") } })
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable private fun StoryReader(story: SavedStory, library: FamilyLibrary,
    save: (String, Int) -> Unit, appearance: (Int, String) -> Unit, back: () -> Unit, error: String?,
    listening: ListeningState, audio: NarrationViewModel, narrate: () -> Unit, nextStory: (() -> Unit)?) {
    var offset by rememberSaveable(story.id) { mutableIntStateOf(story.position) }
    var history by rememberSaveable(story.id) { mutableStateOf(intArrayOf()) }
    var settings by remember { mutableStateOf(false) }
    val dark = library.appearance == "Dark"
    val background = if (dark) Color(0xFF202823) else if (library.appearance == "Light") Color.White else Paper
    val foreground = if (dark) Color(0xFFECE9DE) else Ink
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
        error?.let { Text("Reading position couldn't be saved. $it", color = foreground, style = MaterialTheme.typography.bodySmall) }
        if (settings) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { appearance(library.fontSize - 2, library.appearance) }) { Text("A−", color = foreground) }
                OutlinedButton(onClick = { appearance(library.fontSize + 2, library.appearance) }) { Text("A+", color = foreground) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Light", "Sepia", "Dark").forEach { theme ->
                FilterChip(selected = library.appearance == theme, onClick = { appearance(library.fontSize, theme) }, label = { Text(theme) })
            } }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val width = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
            val height = with(density) { (maxHeight - 56.dp).roundToPx() }.coerceAtLeast(1)
            val style = TextStyle(fontFamily = FontFamily.Serif, fontSize = library.fontSize.sp,
                lineHeight = (library.fontSize * 1.55f).sp, color = foreground)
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
        Text(if (offset == 0) "English · Start of story" else "English · ${offset * 100 / story.text.length}% read", color = foreground, style = MaterialTheme.typography.bodySmall)
        LinearProgressIndicator(progress = { (offset.toFloat() / story.text.length).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = narrate, enabled = listening.connected && !listening.preparing) { Text("Narrate") }
            nextStory?.let { TextButton(onClick = it) { Text("Next story") } }
        }
        ListeningControls(listening, audio)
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
