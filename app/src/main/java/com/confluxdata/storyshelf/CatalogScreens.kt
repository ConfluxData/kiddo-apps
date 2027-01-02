package com.confluxdata.storyshelf

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable internal fun CatalogLanguage(language: StoryLanguage, change: (StoryLanguage) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Story language", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        BundledCatalog.languages.forEach { item -> FilterChip(selected = item == language, onClick = { change(item) },
            label = { Text(when (item) { StoryLanguage.MARATHI -> "मराठी"; StoryLanguage.HINDI -> "हिन्दी"; else -> "English" }) }) }
    }
}

@Composable internal fun ExploreBookshelf(profile: ChildProfile?, language: StoryLanguage,
    changeLanguage: (StoryLanguage) -> Unit, collection: (String) -> Unit, story: (String) -> Unit,
    radio: () -> Unit, busy: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(if (profile == null) "A world of stories" else "Hello, ${profile.name}", style = MaterialTheme.typography.headlineMedium)
        Text("Read a little. Imagine a lot.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    CatalogLanguage(language, changeLanguage)
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF176B63)), shape = RoundedCornerShape(26.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("STORY RADIO", color = Color(0xFFF4C95D), style = MaterialTheme.typography.labelMedium)
                Text("One story.\nThen another.", color = Color.White, fontFamily = FontFamily.Serif, fontSize = 24.sp, lineHeight = 29.sp)
                FilledTonalButton(onClick = radio, enabled = !busy, colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFFF4C95D), contentColor = Color(0xFF243447))) {
                    Text("Start listening")
                }
            }
            Spacer(Modifier.width(8.dp))
            Image(painterResource(R.drawable.bookbunny_mascot), contentDescription = null, modifier = Modifier.size(72.dp))
        }
    }
    Text("Included stories · no story model needed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    PublisherCatalog.snapshot.collections.forEach { lane ->
        if (lane.storyIds.any { BundledCatalog.story(it).supports(language) })
            CollectionLane(lane, profile, language, { collection(lane.id) }, story)
        else PaperCard("New · ${lane.title}") {
            val availableLanguage = BundledCatalog.languages.first { lang -> lane.storyIds.any { BundledCatalog.story(it).supports(lang) } }
            Text("This collection is available in ${availableLanguage.label}.")
            TextButton(onClick = { changeLanguage(availableLanguage); collection(lane.id) }) { Text("Explore in ${availableLanguage.label}") }
        }
    }
    if (PublisherRamayanaSeries.stories.isNotEmpty() && PublisherCatalog.stories.isEmpty()) {
        val seriesLanguage = requireNotNull(PublisherRamayanaSeries.language)
        if (language == seriesLanguage) {
            CollectionLane(BundledCatalog.collection("ramayana-series-v1"), profile, language, { collection("ramayana-series-v1") }, story)
        } else PaperCard("New · Ramayana · 21 stories") {
            Text("The reviewed series is available in ${seriesLanguage.label}, for ages 5+.")
            TextButton(onClick = { changeLanguage(seriesLanguage); collection("ramayana-series-v1") }) { Text("Explore in ${seriesLanguage.label}") }
        }
    }
    if (language == StoryLanguage.ENGLISH) {
        CollectionLane(BundledCatalog.collection("ramayana-long-v1"), profile, language, { collection("ramayana-long-v1") }, story)
    } else {
        PaperCard("New · Longer Ramayana stories") {
            Text("Three stories are available in English, for ages 6+. Marathi editions are not available yet.")
            TextButton(onClick = { changeLanguage(StoryLanguage.ENGLISH); collection("ramayana-long-v1") }) { Text("Explore in English") }
        }
    }
    listOf("ramayana", "mahabharata").forEach { id ->
        val lane = BundledCatalog.collection(id)
        CollectionLane(lane, profile, language, { collection(id) }, story)
    }
    Text("Meet the characters", style = MaterialTheme.typography.headlineMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        listOf("hanuman", "ganapati").forEach { id ->
            val item = BundledCatalog.collection(id)
            Card(onClick = { collection(id) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BookArtwork(item.art, Modifier.clip(CircleShape), height = 120.dp)
                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                    Text("Meet ${item.title} ›", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    CollectionLane(BundledCatalog.collection("animals"), profile, language, { collection("animals") }, story)
    Text("A small starter library. More collections will grow here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable private fun CollectionLane(collection: CatalogCollection, profile: ChildProfile?, language: StoryLanguage, open: () -> Unit, story: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(collection.title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = open, modifier = Modifier.semantics { contentDescription = "Open ${collection.title} collection" }) { Text("See all ›") }
    }
    val items = BundledCatalog.available(collection, profile, language)
    if (items.isEmpty()) {
        OutlinedCard(onClick = open, modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
            Text("For a little later", style = MaterialTheme.typography.titleMedium)
            Text("${collection.title} starts at age ${collection.storyIds.minOf { BundledCatalog.story(it).minimumAge }}. Explore animal tales for now.")
        } }
    } else LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        items(items, key = { it.id }) { item ->
            Card(onClick = { story(item.id) }, modifier = Modifier.width(166.dp), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BookArtwork(item.art, height = 144.dp)
                    Text(item.edition(language).title, style = MaterialTheme.typography.titleMedium, minLines = 2, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text("${language.label} · Ages ${item.minimumAge}+", style = MaterialTheme.typography.bodySmall)
                    item.estimatedMinutes?.let { Text("About ${it.first}–${it.last} min", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

@Composable internal fun CatalogCollectionScreen(collection: CatalogCollection, profile: ChildProfile?, language: StoryLanguage,
    changeLanguage: (StoryLanguage) -> Unit, story: (String) -> Unit, play: () -> Unit, save: () -> Unit, busy: Boolean, saved: Boolean) {
    BookArtwork(collection.art, height = 218.dp)
    Heading(collection.title, collection.subtitle)
    CatalogLanguage(language, changeLanguage)
    val available = BundledCatalog.available(collection, profile, language)
    val supportsLanguage = collection.storyIds.any { BundledCatalog.story(it).supports(language) }
    Text("${available.size} ${if (profile == null) "included" else "for this profile"} · ${language.label}", style = MaterialTheme.typography.bodyMedium)
    Button(onClick = play, enabled = !busy && available.isNotEmpty(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Play all stories") }
    OutlinedButton(onClick = save, enabled = !busy && available.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text(if (saved) "Saved to your bookshelf" else "Save collection") }
    if (profile == null) Text("Choose a profile when you read or listen. Each profile has its own age range and saved progress.", style = MaterialTheme.typography.bodySmall)
    if (!supportsLanguage) {
        val availableLanguage = BundledCatalog.languages.first { lang -> collection.storyIds.any { BundledCatalog.story(it).supports(lang) } }
        val name = when (availableLanguage) { StoryLanguage.ENGLISH -> "English"; StoryLanguage.MARATHI -> "Marathi"; else -> "Hindi" }
        Text("These stories are currently available in $name only. Choose $name above to read or listen.")
    }
    else if (available.isEmpty()) Text("These stories are for an older age range. Animal tales include stories for little listeners.")
    if (available.size > 64) Text("Play all and Save collection include the first 64 available stories. Every story can also be opened below.")
    collection.storyIds.map(BundledCatalog::story).filter { it.supports(language) }.forEachIndexed { index, item ->
        CatalogStoryRow(item, language, index + 1, item.available(profile, language), { story(item.id) })
    }
    Text("Traditional stories, gently abridged. Versions differ between families and traditions.", style = MaterialTheme.typography.bodySmall)
}

@Composable internal fun CatalogStoryRow(item: CatalogStory, language: StoryLanguage, number: Int, available: Boolean = true, open: () -> Unit) {
    Card(onClick = open, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(72.dp)) { BookArtwork(item.art, height = 76.dp) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("$number. ${item.edition(language).title}", style = MaterialTheme.typography.titleMedium)
                Text(if (available) "${language.label} · Read or listen" else "For ages ${item.minimumAge}+", style = MaterialTheme.typography.bodySmall)
            }
            Text("›", fontSize = 24.sp)
        }
    }
}

@Composable internal fun CatalogStoryScreen(item: CatalogStory, language: StoryLanguage, profile: ChildProfile?, saved: Boolean,
    busy: Boolean, read: () -> Unit, listen: () -> Unit, save: () -> Unit, setupProfile: () -> Unit, remove: () -> Unit) {
    if (!item.supports(language)) {
        val availableLanguage = BundledCatalog.languages.first(item::supports)
        Heading(item.edition(availableLanguage).title, "${availableLanguage.label} edition")
        Text("This story is available in ${availableLanguage.label} only. Return to its collection and choose that language to read or listen.")
        return
    }
    val edition = item.edition(language)
    BookArtwork(item.art, height = 240.dp)
    Heading(edition.title, "${language.label} · Ages ${item.minimumAge}+ · Included")
    Text(edition.text.substringBefore("\n\n"), style = MaterialTheme.typography.bodyLarge)
    item.estimatedMinutes?.let { Text("About ${it.first}–${it.last} minutes at 1×. Length varies with the installed voice.", style = MaterialTheme.typography.bodySmall) }
    item.contentNote?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    val available = item.available(profile, language)
    if (available) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = read, enabled = !busy, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text("Read story") }
            OutlinedButton(onClick = listen, enabled = !busy, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text("Listen") }
        }
        OutlinedButton(onClick = save, enabled = !busy && !saved, modifier = Modifier.fillMaxWidth()) { Text(if (saved) "On your bookshelf" else "Save to bookshelf") }
        Text(if (profile == null) "Add a profile to keep reading and listening progress." else "Opening a story keeps a copy on ${profile.name}'s bookshelf.", style = MaterialTheme.typography.bodySmall)
    } else {
        PaperCard("For a little later") { Text("This edition starts at age ${item.minimumAge}. Stories follow the youngest age in this profile.")
            TextButton(onClick = setupProfile) { Text("View profile age range") } }
    }
    var credits by remember(item.id) { mutableStateOf(false) }
    TextButton(onClick = { credits = !credits }) { Text(if (credits) "Hide story credits" else "Story credits & source") }
    if (credits) {
        Text(item.credit, style = MaterialTheme.typography.bodySmall)
        item.sourceUrl?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        Text("Text is newly written for BookBunny; illustrations are original. " + if (item.marathi == null) "This edition is in English." else "Marathi editions are included text and need no translation download.", style = MaterialTheme.typography.bodySmall)
    }
    var removing by remember(item.id, language) { mutableStateOf(false) }
    if (saved) TextButton(onClick = { removing = true }, enabled = !busy) { Text("Remove saved copy") }
    if (removing) ConfirmDelete("Remove saved copy?", "This profile's progress and playlist references will be removed. The included story stays in Explore.", { removing = false }) {
        remove(); removing = false
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable internal fun StoryRadioScreen(state: ListeningState, audio: NarrationViewModel, library: FamilyLibrary, autoplay: (Boolean) -> Unit, read: (SavedStory) -> Unit) {
    Text("STORY RADIO", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
    val current = library.stories.firstOrNull { it.id == state.storyId && it.profileId == state.profileId }
    val art = current?.catalogId?.let { id -> BundledCatalog.stories.firstOrNull { it.id == id }?.art }
    BookArtwork(art ?: "rabbit", height = 248.dp)
    Heading(state.title.ifBlank { "Your next adventure" }, if (state.queue.isEmpty()) "Offline narration" else "Story ${state.queueIndex + 1} of ${state.queue.size} · Offline narration")
    ListeningControls(state, audio, initiallyExpanded = true)
    current?.takeIf { it.approved && it.complete }?.let { item -> OutlinedButton(onClick = { read(item) }, modifier = Modifier.fillMaxWidth()) { Text("Read this story") } }
    if (state.queue.isNotEmpty()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text("Autoplay", style = MaterialTheme.typography.titleMedium); Text("Continue to the next story", style = MaterialTheme.typography.bodySmall) }
            Switch(checked = library.autoplay, onCheckedChange = autoplay)
        }
        Text("Up next", style = MaterialTheme.typography.headlineMedium)
        state.queue.drop(state.queueIndex + 1).forEach { entry ->
            OutlinedButton(onClick = { audio.selectEntry(entry.entryId) }, enabled = !state.preparing, modifier = Modifier.fillMaxWidth()) {
                Text(entry.title, modifier = Modifier.weight(1f)); Text("›")
            }
        }
        if (state.queueIndex == state.queue.lastIndex) Text("You're on the last story. Explore the bookshelf for another adventure.")
    } else if (!state.preparing && state.error == null) Text("Choose a story or tap Start listening on the bookshelf.")
}
