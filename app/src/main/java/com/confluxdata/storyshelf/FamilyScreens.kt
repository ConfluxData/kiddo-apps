package com.confluxdata.storyshelf

import android.content.Intent
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.common.api.ApiException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable fun FamilyApp(family: FamilyViewModel, lab: StoryLabViewModel, narration: NarrationViewModel, drive: DriveViewModel, updates: AppUpdates) {
    val appName = stringResource(R.string.app_name)
    val state by family.state.collectAsState()
    val engine by lab.state.collectAsState()
    val audio by narration.state.collectAsState()
    val cloud by drive.state.collectAsState()
    val appUpdate by updates.state.collectAsState()
    LaunchedEffect(Unit) { updates.opened() }
    val activity = LocalContext.current.findActivity()
    val authorization = remember(activity) { activity?.let { Identity.getAuthorizationClient(it) } }
    val googlePermission = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val data = result.data
        if (data == null || authorization == null) drive.authorizationFailed(cancelled = true)
        else runCatching { authorization.getAuthorizationResultFromIntent(data) }.onSuccess {
            if (result.resultCode == Activity.RESULT_OK) drive.authorized(it) else drive.authorizationFailed(cancelled = true)
        }.onFailure { drive.authorizationFailed(code = (it as? ApiException)?.statusCode) }
    }
    val connectDrive: (Boolean) -> Unit = { interactive ->
        if (authorization == null) drive.authorizationFailed()
        else if (drive.authorizing()) authorization.authorize(AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(DriveApi.SCOPE))).build())
            .addOnSuccessListener { result ->
                if (result.hasResolution()) {
                    val intent = result.pendingIntent
                    if (interactive && intent != null) runCatching { googlePermission.launch(IntentSenderRequest.Builder(intent.intentSender).build()) }
                        .onFailure { drive.authorizationFailed(code = (it as? ApiException)?.statusCode) }
                    else drive.authorizationFailed()
                } else drive.authorized(result)
            }.addOnFailureListener { drive.authorizationFailed(code = (it as? ApiException)?.statusCode) }
    }
    LaunchedEffect(Unit) { drive.attach(family); if (cloud.enabled && !cloud.connected && !cloud.busy) connectDrive(false) }
    LaunchedEffect(state.library, state.ready, state.saving, engine.tokenSize, cloud.connected) {
        if (state.ready && !state.saving) drive.localChanged()
    }
    var page by rememberSaveable { mutableStateOf("bookshelf") }
    var section by rememberSaveable { mutableStateOf("bookshelf") }
    var shelfTab by rememberSaveable { mutableStateOf("Explore stories") }
    var savedTab by rememberSaveable { mutableStateOf("Stories") }
    var catalogLanguageTag by rememberSaveable { mutableStateOf("en") }
    var catalogCollectionId by rememberSaveable { mutableStateOf<String?>(null) }
    var catalogStoryId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(state.ready, state.library.catalogLanguage) {
        if (state.ready) catalogLanguageTag = state.library.catalogLanguage.tag
    }
    // Render the persisted selection: optimistic tags can be overwritten by an older
    // queued save when a reader switches languages quickly after saving a collection.
    val changeCatalogLanguage: (StoryLanguage) -> Unit = { language ->
        // Also refresh the tag for a no-op saved preference after viewing another edition.
        family.catalogLanguage(language) { catalogLanguageTag = language.tag }
    }
    var createTab by rememberSaveable { mutableStateOf("Generate") }
    var profilePicker by remember { mutableStateOf(false) }
    var profileEditor by remember { mutableStateOf(false) }
    var editProfile by remember { mutableStateOf<String?>(null) }
    var storyId by rememberSaveable { mutableStateOf<String?>(null) }
    var editStoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var readingGroup by rememberSaveable { mutableStateOf<String?>(null) }
    var readingEntry by rememberSaveable { mutableStateOf<String?>(null) }
    var tier by rememberSaveable { mutableStateOf("Free") }
    var languageTag by rememberSaveable { mutableStateOf("en") }
    var mood by rememberSaveable { mutableStateOf("Gentle") }
    var length by rememberSaveable { mutableStateOf("Short") }
    var savedDraftId by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) lab.selectedModelFile(uri, false) }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> if (uri != null) lab.selectedModelFile(uri, true) }
    val selected = state.library.profiles.firstOrNull { it.id == state.selectedProfile }
    val story = state.library.stories.firstOrNull { it.id == storyId && it.profileId == selected?.id }
    val busy = state.saving || engine.busy
    val catalogLanguage = BundledCatalog.shelfLanguage(catalogLanguageTag, state.library.catalogLanguage)
    val openStory: (SavedStory) -> Unit = {
        storyId = it.id; readingGroup = null; readingEntry = null
        if (it.source == StorySource.BUNDLED && BundledCatalog.matches(it)) {
            catalogStoryId = it.catalogId; catalogLanguageTag = it.language.tag; page = "catalog-story"
        } else page = "story"
    }
    val openCatalog: (String) -> Unit = { id ->
        catalogStoryId = id; storyId = selected?.let { BundledCatalog.story(id).savedId(it.id, catalogLanguage) }
        readingGroup = null; readingEntry = null; page = "catalog-story"
    }
    val needProfile: () -> Unit = { editProfile = selected?.id; profileEditor = true }
    val catalogAction: (String) -> Unit = { action ->
        val child = selected
        val id = catalogStoryId
        if (child == null || child.ageFrom == null) needProfile()
        else if (id != null) family.saveCatalog(child.id, id, catalogLanguage) { item ->
            storyId = item.id
            if (action == "read") page = "reader"
            else if (action == "listen") { narration.narrate(family.state.value.library, child.id, item); page = "player" }
        }
    }
    val collectionAction: (String, Boolean) -> Unit = { id, play ->
        val child = selected
        if (child == null || child.ageFrom == null) needProfile()
        else family.saveCatalogCollection(child.id, id, catalogLanguage) { library, group ->
            if (play) { narration.narrateGroup(library, group); page = "player" }
        }
    }
    val saved: (String) -> Unit = { id -> storyId = id; section = "bookshelf"; page = "story"; editStoryId = null }
    LaunchedEffect(engine.draft?.id, state.ready) {
        val draft = engine.draft
        if (state.ready && draft != null && draft.complete && savedDraftId != draft.id) {
            savedDraftId = draft.id
            family.saveGenerated(draft) { id -> saved(id); lab.clearDraft() }
        }
    }
    val openEntry: (String, StoryEntry, SavedStory) -> Unit = { group, entry, item ->
        readingGroup = group; readingEntry = entry.id; storyId = item.id
        family.readingGroup(group, entry.id); page = "reader"
    }
    val next = readingGroup?.let { state.library.resolve(it).dropWhile { pair -> pair.first.id != readingEntry }.drop(1).firstOrNull() }
    val contentScroll = remember(page, catalogCollectionId, catalogStoryId, state.selectedProfile, shelfTab) { androidx.compose.foundation.ScrollState(0) }
    val back: () -> Unit = {
        family.clearError()
        if (page == "reader" && story?.source == StorySource.BUNDLED) {
            catalogStoryId = story.catalogId; catalogLanguageTag = story.language.tag
        }
        page = when (page) { "reader" -> if (story?.source == StorySource.BUNDLED) "catalog-story" else if (story != null) "story" else "bookshelf"
            "player" -> "bookshelf"
            "catalog-story" -> if (catalogCollectionId != null) "catalog-collection" else "bookshelf"
            "catalog-collection" -> "bookshelf"
            "story", "collections" -> "bookshelf"
            "profiles", "models", "storage", "reading", "voice", "credits", "about" -> "settings"
            "drafts" -> "create"
            else -> "bookshelf" }
    }
    BackHandler(page != "bookshelf" && !profileEditor && !profilePicker) { if (!state.saving) back() }
    StoryTheme {
        if (state.loading) Surface(Modifier.fillMaxSize()) { Box(contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        else if (!state.ready) Surface(Modifier.fillMaxSize()) { Column(Modifier.safeDrawingPadding().padding(24.dp)) {
            Text(state.error ?: "Library unavailable. Your files are preserved.")
            Button(onClick = family::reload) { Text("Retry") }
        } }
        else if (page == "reader" && story != null && story.approved && story.complete) {
            StoryTheme(dark = state.library.appearance == "Dark") { StoryReader(story, state.library, family::progress, family::appearance,
                { family.clearError(); section = "bookshelf"; page = "bookshelf" }, state.error, audio, narration,
                { narration.narrate(state.library, story.profileId, story) },
                if (next == null) null else { { readingGroup?.let { openEntry(it, next.first, next.second) } } }, family::readerStyle, { page = "player" }) }
        } else Scaffold(
            topBar = { Column(Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 6.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (page !in listOf("bookshelf", "create", "settings")) TextButton(onClick = back) { Text("‹ Back") }
                    else {
                        Image(painterResource(R.drawable.bookbunny_mascot), contentDescription = null, modifier = Modifier.size(36.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(appName, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    selected?.let { child ->
                        FilledTonalButton(onClick = { profilePicker = true }, enabled = !busy,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = storyAccent(child.avatar),
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer)) {
                            Text("${child.name} ▾", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 90.dp))
                        }
                    } ?: TextButton(onClick = needProfile, enabled = !busy) { Text("Add profile") }
                }
                if (state.saving) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (engine.busy && page !in listOf("create", "models")) {
                    TextButton(onClick = { page = if (engine.generationProgress != null) "create" else "models" }) {
                        Text(engine.generationProgress?.let { "${it.stage.label} · ${engine.generationSeconds}s · ${it.tokens} tokens" }
                            ?: engine.status, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                // Keep the two shelf destinations reachable while the story lanes scroll.
                if (page == "bookshelf") TwoTabs(shelfTab, listOf("Explore stories", "My saved stories")) { shelfTab = it }
            } },
            bottomBar = { Column {
                if (page != "player" && (audio.hasAudio || audio.preparing || audio.error != null)) {
                    Surface(color = MaterialTheme.colorScheme.primaryContainer) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { page = "player" }, modifier = Modifier.weight(1f)) {
                                Column {
                                    Text(if (audio.preparing) audio.status else audio.error ?: audio.title,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    if (audio.machineTranslated) TranslationAttribution(compact = true)
                                }
                            }
                            if (audio.hasAudio) TextButton(onClick = narration::toggle) { Text(if (audio.playing) "Pause" else "Play") }
                            if (audio.preparing) TextButton(onClick = narration::cancelPreparation) { Text("Cancel") }
                        }
                    }
                }
                if (page != "player") NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    listOf(Triple("bookshelf", "Bookshelf", "▤"), Triple("create", "Create", "+"), Triple("settings", "Settings", "⚙")).forEach { (route, label, icon) ->
                        NavigationBarItem(selected = section == route, onClick = { family.clearError(); section = route; page = route },
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary, indicatorColor = MaterialTheme.colorScheme.primaryContainer),
                            icon = { Text(icon, fontSize = 24.sp) }, label = { Text(if (route == "settings" && appUpdate.available != null) "Settings · Update" else label) })
                    }
                }
            } },
        ) { inset ->
            Column(Modifier.padding(inset).fillMaxSize().imePadding().verticalScroll(contentScroll)
                .padding(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                when {
                    selected == null && page !in listOf("bookshelf", "catalog-collection", "catalog-story", "player", "settings", "profiles", "storage", "models", "voice", "credits", "about", "reading") -> {
                        Heading("A little adventure starts here", "Create a profile and build a bookshelf of stories to read or listen to.")
                        StoryCover("A world of stories", 1)
                        Button(onClick = { editProfile = null; profileEditor = true }, modifier = Modifier.fillMaxWidth()) { Text("Create first profile") }
                        Text("Up to three profiles. Each has its own age range and bookshelf.")
                    }
                    page == "bookshelf" -> {
                        if (shelfTab == "Explore stories") ExploreBookshelf(selected, catalogLanguage,
                            changeCatalogLanguage, { catalogCollectionId = it; page = "catalog-collection" },
                            { catalogCollectionId = null; openCatalog(it) }, { collectionAction("radio", true) }, busy || audio.preparing)
                        else if (selected == null) PaperCard("A bookshelf of your own") {
                            Text("Add a profile to save stories and keep your place. Up to three profiles, each with its own bookshelf.")
                            Button(onClick = needProfile) { Text("Add profile") }
                        }
                        else {
                            Heading("${selected.name}'s bookshelf", selected.ageLabel)
                            TwoTabs(savedTab, listOf("Stories", "Playlists")) { savedTab = it }
                            if (savedTab == "Playlists") GroupScreen(state, selected, family, narration, audio, openEntry, GroupKind.PLAYLIST)
                            else {
                            val stories = state.library.shelf(selected.id)
                            stories.firstOrNull { it.position > 0 }?.let { item -> PaperCard("Continue reading") {
                                Text(item.title, style = MaterialTheme.typography.titleLarge)
                                LinearProgressIndicator(progress = { item.position.toFloat() / item.text.length }, modifier = Modifier.fillMaxWidth())
                                Button(onClick = { storyId = item.id; readingGroup = null; page = "reader" }) { Text("Continue reading") }
                            } }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("My stories", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                                TextButton(onClick = { page = "collections" }) { Text("Collections ›") }
                            }
                            if (stories.isEmpty()) PaperCard("Your first story is waiting") {
                                Text("Make a new adventure or bring a story you already have.")
                                Button(onClick = { section = "create"; createTab = "Generate"; page = "create" }) { Text("Generate a story") }
                                OutlinedButton(onClick = { section = "create"; createTab = "Bring your story"; editStoryId = null; page = "create" }) { Text("Bring your story") }
                            }
                            stories.chunked(2).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                row.forEach { item ->
                                    Card(onClick = { openStory(item) }, modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            item.catalogId?.let { id -> BundledCatalog.stories.firstOrNull { it.id == id } }?.let { catalog -> BookArtwork(catalog.art, height = 138.dp) }
                                                ?: StoryCover(item.title, stories.indexOf(item) + selected.avatar)
                                            Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                            Text(item.language.label, style = MaterialTheme.typography.bodySmall)
                                            if (item.machineTranslated) TranslationAttribution(compact = true)
                                        }
                                    }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            } }
                            }
                        }
                    }
                    page == "catalog-collection" && catalogCollectionId != null -> {
                        val collection = BundledCatalog.collection(catalogCollectionId!!)
                        val available = BundledCatalog.available(collection, selected, catalogLanguage)
                        val isSaved = selected != null && available.isNotEmpty() && available.all { item ->
                            state.library.shelf(selected.id).any { it.id == item.savedId(selected.id, catalogLanguage) }
                        }
                        CatalogCollectionScreen(collection, selected, catalogLanguage, changeCatalogLanguage, openCatalog,
                            { collectionAction(collection.id, true) }, { collectionAction(collection.id, false) }, busy || audio.preparing, isSaved)
                    }
                    page == "catalog-story" && catalogStoryId != null -> {
                        val item = BundledCatalog.story(catalogStoryId!!)
                        val isSaved = selected != null && state.library.shelf(selected.id).any { it.id == item.savedId(selected.id, catalogLanguage) }
                        CatalogStoryScreen(item, catalogLanguage, selected, isSaved, busy || audio.preparing,
                            { catalogAction("read") }, { catalogAction("listen") }, { catalogAction("save") }, needProfile,
                            { selected?.let { family.delete(item.savedId(it.id, catalogLanguage)) } })
                    }
                    page == "story" && story != null -> {
                        StoryCover(story.title, selected?.avatar ?: 0)
                        Heading(story.title, "${story.language.label} · ${selected?.name.orEmpty()}")
                        Text(story.text.take(180), maxLines = 5, overflow = TextOverflow.Ellipsis)
                        if (story.machineTranslated) TranslationAttribution()
                        if (story.approved && story.complete) {
                            Button(onClick = { page = "reader" }, modifier = Modifier.fillMaxWidth()) { Text("Read story") }
                            OutlinedButton(onClick = { narration.narrate(state.library, story.profileId, story); page = "player" }, enabled = audio.connected && !audio.preparing && !state.saving, modifier = Modifier.fillMaxWidth()) { Text("Narrate") }
                            var addGroup by remember { mutableStateOf(false) }
                            OutlinedButton(onClick = { addGroup = true }) { Text("Add to playlist or collection") }
                            if (addGroup) AlertDialog(onDismissRequest = { addGroup = false }, title = { Text("Gather this story") },
                                text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                                    val groups = state.library.groups.filter { it.profileId == story.profileId && !BundledCatalog.isCollection(it) }
                                    if (groups.isEmpty()) Text("Create a playlist or collection in Bookshelf first.")
                                    groups.forEach { group -> TextButton(onClick = { family.addToGroup(group.id, story.id); addGroup = false }, enabled = !state.saving) { Text(group.title) } }
                                } }, confirmButton = { TextButton(onClick = { addGroup = false }) { Text("Close") } })
                        } else Text("This saved draft is unavailable for reading or narration. Complete or replace the text and save it to run the content checks.")
                        if (story.source != StorySource.BUNDLED) OutlinedButton(onClick = { editStoryId = story.id; section = "create"; createTab = "Bring your story"; page = "create" }) { Text("Edit story") }
                        var deleting by remember { mutableStateOf(false) }
                        TextButton(onClick = { deleting = true }, enabled = !state.saving) { Text("Delete story") }
                        if (deleting) ConfirmDelete("Delete this story?", "Its text, reading progress and playlist references will be removed.", { deleting = false }) {
                            family.delete(story.id) { deleting = false; page = "bookshelf" }
                        }
                    }
                    page == "create" && selected != null -> {
                        Heading("Create a story", "${selected.name} · ${selected.ageLabel}")
                        TwoTabs(createTab, listOf("Generate", "Bring your story")) { if (!engine.busy) { createTab = it; editStoryId = null; family.clearError() } }
                        if (createTab == "Bring your story") key(selected.id, editStoryId) {
                            StoryImportScreen(state.saving, state.library.stories.firstOrNull { it.id == editStoryId && it.profileId == selected.id },
                                { title, text, language -> family.bringStory(selected.id, title, text, language, editStoryId, saved) }, { page = "bookshelf" })
                        }
                        else {
                            TwoTabs(tier, listOf("Free", "Premium")) { if (!engine.busy) tier = it }
                            if (tier == "Premium") PaperCard("Premium is coming later") {
                                Text("Online generation and credits are not configured. No story idea is sent to a provider.")
                                Button(onClick = { tier = "Free" }) { Text("Use Free on this phone") }
                            } else {
                                Text("On this phone · no premium credits", style = MaterialTheme.typography.bodySmall)
                                OutlinedTextField(engine.idea, lab::ideaChanged, label = { Text("What's the adventure?") }, minLines = 3, maxLines = 6,
                                    enabled = !engine.busy, modifier = Modifier.fillMaxWidth(), supportingText = { Text("${engine.idea.length}/${StoryPolicy.MAX_IDEA}") })
                                LanguageChoice(StoryLanguage.fromTag(languageTag), generating = true, enabled = !engine.busy) { languageTag = it.tag }
                                ChoiceField("Mood", mood, listOf("Gentle", "Funny", "Adventure"), !engine.busy) { mood = it }
                                ChoiceField("Story length", length, listOf("Short", "Medium", "Long"), !engine.busy) { length = it }
                                Text("Longer stories may take more time. Your maximum output budget is ${engine.tokenSize.label}.", style = MaterialTheme.typography.bodySmall)
                                if (selected.ageFrom == null) OutlinedButton(onClick = { editProfile = selected.id; profileEditor = true }, enabled = !engine.busy) { Text("Add this profile's age range") }
                                val modelSupportsLanguage = languageTag != "mr" || engine.translationReady
                                if (!engine.modelReady || !modelSupportsLanguage) OutlinedButton(onClick = { section = "settings"; page = "models" }) {
                                    Text(if (!modelSupportsLanguage) "Set up Marathi language pack" else "Set up Free story model")
                                }
                                Button(onClick = {
                                    savedDraftId = null; family.clearError()
                                    lab.generate(StoryGuidance(selected.id, selected.ageFrom ?: 0, selected.ageTo ?: 0,
                                        StoryLanguage.fromTag(languageTag), mood, length))
                                }, enabled = !busy && engine.modelReady && modelSupportsLanguage && selected.ageFrom != null, modifier = Modifier.fillMaxWidth()) {
                                    Text(if (languageTag == "mr") "Generate & Translate with Google" else "Generate story")
                                }
                                StatusContent(engine, lab::cancel)
                                engine.draft?.let { draft ->
                                    if (draft.complete) OutlinedButton(onClick = { family.saveGenerated(draft) { id -> saved(id); lab.clearDraft() } }, enabled = !state.saving) { Text("Retry saving story") }
                                    else Text("This unfinished story is not in your bookshelf. Try a shorter story.")
                                }
                            }
                        }
                        val unfinished = state.library.stories.count { it.profileId == selected.id && !it.approved }
                        if (unfinished > 0) TextButton(onClick = { page = "drafts" }) { Text("Saved drafts · $unfinished") }
                    }
                    page == "drafts" && selected != null -> {
                        Heading("Saved drafts", "Preserved from your earlier library")
                        Text("These stories stay off the bookshelf until completed and saved through the content checks.")
                        state.library.stories.filter { it.profileId == selected.id && !it.approved }.forEach { item ->
                            OutlinedButton(onClick = { openStory(item) }, modifier = Modifier.fillMaxWidth()) { Text(item.title) }
                        }
                    }
                    page == "collections" && selected != null -> GroupScreen(state, selected, family, narration, audio, openEntry, GroupKind.COLLECTION)
                    page == "profiles" -> {
                        Heading("Your profiles", "${state.library.profiles.size} of 3 profiles")
                        state.library.profiles.forEach { child -> PaperCard("${animal(child.avatar)} · ${child.name}") {
                            Text("${child.ageLabel} · ${state.library.shelf(child.id).size} stories")
                            OutlinedButton(onClick = { editProfile = child.id; profileEditor = true }) { Text("Edit profile") }
                        } }
                        Button(onClick = { editProfile = null; profileEditor = true }, enabled = state.library.profiles.size < 3 && !state.saving) {
                            Text(if (state.library.profiles.size < 3) "Add profile" else "Three-profile limit reached")
                        }
                    }
                    page == "settings" -> {
                        Heading("Settings", "Make $appName comfortable for you")
                        appUpdate.available?.let { release ->
                            PaperCard("BookBunny update available") {
                                Text("Version ${release.versionName} · Stories ${release.catalogVersion}")
                                TextButton(onClick = { page = "updates" }) { Text("See update") }
                            }
                        }
                        listOf("profiles" to "Profiles & age ranges", "models" to "Free story model", "storage" to "Storage & Google Drive",
                            "reading" to "Reading appearance", "voice" to "Voice & audio", "updates" to "App & story updates", "credits" to "Premium & credits", "about" to "Help & about").forEach { (route, title) ->
                            OutlinedButton(onClick = { page = route }, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
                                Text(title, modifier = Modifier.weight(1f)); Text("›")
                            }
                        }
                    }
                    page == "updates" -> {
                        val context = LocalContext.current
                        var openError by remember { mutableStateOf(false) }
                        Heading("App & story updates", "Keep your included stories up to date")
                        Text("App ${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE}")
                        Text("Included stories: ${PublisherCatalog.snapshot.version}")
                        Text("Updates include new stories in a new app version. Your saved stories stay on this phone.")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Check when app opens", Modifier.weight(1f))
                            Switch(checked = appUpdate.automatic, onCheckedChange = updates::automatic)
                        }
                        Text("Checks a small public file on GitHub at most once a day. GitHub receives your network address; no profiles, stories or library data are sent. Reading works offline.", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = updates::check, enabled = !appUpdate.checking) { Text(if (appUpdate.checking) "Checking…" else "Check for updates") }
                        appUpdate.message?.let { Text(it) }
                        appUpdate.available?.let { release ->
                            Button(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(release.url))) }.onFailure { openError = true } }) { Text("Open BookBunny update") }
                            Text("Your browser opens the release page. Android asks before installing the new APK.")
                        }
                        if (openError) Text("Couldn't open the browser. Try again when a browser is available.")
                    }
                    page == "models" -> {
                        Heading("Free story model", "Set up once, then create offline")
                        ModelSettings(engine.busy, engine.modelReady, engine.folderLabel, engine.tokenSize,
                            { folderPicker.launch(null) }, { picker.launch(arrayOf("*/*")) }, lab::downloadModel, lab::checkSavedModel, lab::changeTokenSize)
                        TranslationSetup(engine, lab::downloadTranslation, lab::checkTranslation, lab::disableTranslation)
                        StatusContent(engine, lab::cancel)
                    }
                    page == "storage" -> {
                        DriveScreen(cloud, state, family.hasRestoreUndo(), engine.busy || state.saving,
                            { connectDrive(true) }, drive,
                            { backup -> narration.stop(); drive.preview(backup) },
                            { narration.stop(); drive.previewUndo() },
                            { pending -> family.restoreSnapshot(pending.remote, pending.localFingerprint) {
                                lab.clearDraft(); lab.refreshTokenSettings(); storyId = null; editStoryId = null
                                readingGroup = null; readingEntry = null; drive.restored()
                            } })
                    }
                    page == "reading" -> {
                        Heading("Reading appearance", "Find your comfortable page")
                        var previewSize by remember(state.library.fontSize) { mutableFloatStateOf(state.library.fontSize.toFloat()) }
                        Text("Text size · ${previewSize.toInt()}")
                        Slider(value = previewSize, onValueChange = { previewSize = it },
                            onValueChangeFinished = { family.appearance(previewSize.toInt(), state.library.appearance) }, valueRange = 16f..32f, steps = 7)
                        ChoiceField("Font", state.library.readerFont, listOf("Book serif", "Simple sans serif")) { family.readerStyle(it, state.library.readerSpacing) }
                        ChoiceField("Spacing", state.library.readerSpacing, listOf("Compact", "Comfortable", "Roomy")) { family.readerStyle(state.library.readerFont, it) }
                        ChoiceField("Page appearance", state.library.appearance, listOf("Light", "Sepia", "Dark")) { family.appearance(state.library.fontSize, it) }
                        PaperCard("A little preview") { Text("The little lantern glowed as everyone found their way home.", fontSize = state.library.fontSize.sp) }
                    }
                    page == "voice" -> {
                        val context = LocalContext.current
                        var settingsError by remember { mutableStateOf<String?>(null) }
                        Heading("Voice & audio", "Listen in the story's language")
                        Text("Narrate checks for an installed offline voice matching each story. Voice availability and quality depend on this phone.")
                        OutlinedButton(onClick = { runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS")) }
                            .onFailure { settingsError = "Open Android Settings and search for Text-to-speech to manage voices." } }) { Text("Android speech settings") }
                        settingsError?.let { Text(it) }
                        OutlinedButton(onClick = { narration.clearCache() }, enabled = !audio.preparing) { Text("Clear cached narration") }
                        Text("Saved stories remain when cached audio is cleared.", style = MaterialTheme.typography.bodySmall)
                        ListeningControls(audio, narration)
                    }
                    page == "credits" -> {
                        Heading("Premium & credits", "Free stories stay on this phone")
                        PaperCard("Free") { Text("Included stories to read or listen to, plus optional local generation after model setup. No premium credits are spent.") }
                        PaperCard("Premium · planned") { Text("Provider connection, credit allowance and pricing are not configured. No purchases or API calls are enabled.") }
                    }
                    page == "player" -> {
                        StoryRadioScreen(audio, narration, state.library, { enabled -> family.autoplay(enabled); narration.autoplay(enabled) }) { item ->
                            if (item.profileId == selected?.id) {
                                storyId = item.id; catalogStoryId = item.catalogId
                                if (item.source == StorySource.BUNDLED) catalogLanguageTag = item.language.tag
                                readingGroup = null; readingEntry = null; page = "reader"
                            }
                        }
                    }
                    else -> {
                        Image(painterResource(R.drawable.bookbunny_mascot), contentDescription = null, modifier = Modifier.size(96.dp))
                        Heading(appName, "Stories to read, listen to and keep together")
                        Text("Explore included stories, read at your own pace or listen to a collection. Create an original adventure with an optional local model, or use Bring your story. Each profile keeps its own bookshelf.")
                        Text("Content checks are limited and do not guarantee that every story is suitable. This is a family prototype.", style = MaterialTheme.typography.bodySmall)
                        Text("Version ${BuildConfig.VERSION_NAME} · Android 16+ · Included catalog ${PublisherCatalog.snapshot.version}. Story credits are on each included story. Optional local model powered by llama.cpp and Qwen; model files retain their Apache 2.0 licence.", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        if (profilePicker) AlertDialog(onDismissRequest = { profilePicker = false }, title = { Text("Who's reading?") }, text = { Column {
            state.library.profiles.forEach { child -> FilledTonalButton(onClick = {
                narration.stop(); lab.clearDraft(); family.selectProfile(child.id); storyId = null; editStoryId = null
                readingGroup = null; readingEntry = null; section = "bookshelf"; page = "bookshelf"; profilePicker = false
            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.filledTonalButtonColors(containerColor = storyAccent(child.avatar), contentColor = MaterialTheme.colorScheme.onSecondaryContainer)) {
                Text("${animal(child.avatar)} · ${child.name} · ${child.ageLabel}")
            } }
        } }, confirmButton = { TextButton(onClick = { profilePicker = false; section = "settings"; page = "profiles" }) { Text("Manage profiles") } },
            dismissButton = { TextButton(onClick = { profilePicker = false }) { Text("Close") } })
        if (profileEditor) ProfileDialog(state, state.library.profiles.firstOrNull { it.id == editProfile }, family) { profileEditor = false }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable internal fun Heading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge)
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable internal fun PaperCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium); content()
        }
    }
}
@Composable internal fun StoryCover(title: String, index: Int) {
    Box(Modifier.fillMaxWidth().height(106.dp).background(storyAccent(index), RoundedCornerShape(12.dp)).padding(12.dp), contentAlignment = Alignment.Center) {
        Text(title, color = MaterialTheme.colorScheme.onSecondaryContainer, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}
@Composable internal fun TwoTabs(selected: String, values: List<String>, change: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { values.forEach { value ->
        FilterChip(selected = selected == value, onClick = { change(value) }, label = { Text(value) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp))
    } }
}
@Composable internal fun ChoiceField(label: String, selected: String, values: List<String>, enabled: Boolean = true, change: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Box {
            OutlinedButton(onClick = { expanded = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                Text(selected, modifier = Modifier.weight(1f)); Text("▾")
            }
            DropdownMenu(expanded, { expanded = false }) { values.forEach { value ->
                DropdownMenuItem(text = { Text(value) }, onClick = { expanded = false; change(value) })
            } }
        }
    }
}
@Composable internal fun LanguageChoice(selected: StoryLanguage?, generating: Boolean, enabled: Boolean, change: (StoryLanguage) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Text(if (generating) "Create story in" else "Story language", style = MaterialTheme.typography.labelLarge)
    Box {
        OutlinedButton(onClick = { expanded = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text(selected?.label ?: "Choose the story's language", modifier = Modifier.weight(1f)); Text("▾")
        }
        DropdownMenu(expanded, { expanded = false }) { StoryLanguage.entries.forEach { language ->
            val available = !generating || language.localGenerationAvailable
            DropdownMenuItem(text = { Text(language.label + if (available) "" else " · coming later") }, enabled = available,
                onClick = { change(language); expanded = false })
        } }
    }
    if (generating) Text(if (selected == StoryLanguage.MARATHI)
        "Generates an English draft, then translates it on this phone with Google. Requires the optional Marathi pack in Settings. English or Marathi ideas are supported; translation quality can vary."
        else "English drafts work locally. Marathi uses an optional on-device language pack. Hindi generation is coming later.", style = MaterialTheme.typography.bodySmall)
}
private fun animal(index: Int) = listOf("Fox", "Bear", "Owl")[index.coerceIn(0, 2)]
@Composable private fun ProfileDialog(state: FamilyState, profile: ChildProfile?, family: FamilyViewModel, close: () -> Unit) {
    var name by remember(profile?.id) { mutableStateOf(profile?.name.orEmpty()) }
    var from by remember(profile?.id) { mutableStateOf(profile?.ageFrom?.toString().orEmpty()) }
    var to by remember(profile?.id) { mutableStateOf(profile?.ageTo?.toString().orEmpty()) }
    var avatar by remember(profile?.id) { mutableIntStateOf(profile?.avatar ?: 0) }
    var deleting by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = { if (!state.saving) close() }, title = { Text(if (profile == null) "Add a profile" else "Edit profile") },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(name, { name = it.take(24) }, label = { Text("Nickname") }, singleLine = true)
            Text("Age range guides vocabulary and themes.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(from, { from = it.filter(Char::isDigit).take(2) }, label = { Text("From age") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(to, { to = it.filter(Char::isDigit).take(2) }, label = { Text("To age") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
            ChoiceField("Profile symbol", animal(avatar), listOf("Fox", "Bear", "Owl")) { avatar = listOf("Fox", "Bear", "Owl").indexOf(it) }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (profile != null) TextButton(onClick = { deleting = true }, enabled = !state.saving) { Text("Remove profile") }
        } }, confirmButton = { TextButton(onClick = {
            family.saveProfile(profile?.id, name, avatar, from.toIntOrNull() ?: 0, to.toIntOrNull() ?: 0, close)
        }, enabled = !state.saving && name.isNotBlank() && from.toIntOrNull() != null && to.toIntOrNull() != null) { Text("Save profile") } },
        dismissButton = { TextButton(onClick = close, enabled = !state.saving) { Text("Cancel") } })
    if (deleting && profile != null) ConfirmDelete("Remove ${profile.name}?", "This removes this profile, its stories, playlists and saved progress.", { deleting = false }) {
        family.deleteProfile(profile.id) { deleting = false; close() }
    }
}
@Composable internal fun ConfirmDelete(title: String, message: String, dismiss: () -> Unit, confirm: () -> Unit) {
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = { Text(message) },
        confirmButton = { TextButton(onClick = confirm) { Text("Delete") } }, dismissButton = { TextButton(onClick = dismiss) { Text("Keep it") } })
}
