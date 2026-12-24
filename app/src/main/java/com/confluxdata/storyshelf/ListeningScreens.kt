package com.confluxdata.storyshelf

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable internal fun ListeningControls(state: ListeningState, audio: NarrationViewModel, initiallyExpanded: Boolean = false) {
    var expanded by remember(initiallyExpanded) { mutableStateOf(initiallyExpanded) }
    if (!state.hasAudio && !state.preparing && state.error == null && state.status.isBlank()) return
    Column(Modifier.fillMaxWidth().then(if (initiallyExpanded) Modifier else Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        if (state.preparing) {
            Text(state.status, style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(Modifier.fillMaxWidth())
            TextButton(onClick = audio::cancelPreparation) { Text("Cancel audio preparation") }
        } else if (state.hasAudio) {
            Text(state.title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            if (state.machineTranslated) TranslationAttribution()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = audio::toggle) { Text(if (state.playing) "Pause" else "Play") }
                OutlinedButton(onClick = audio::stop) { Text("Stop") }
                TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Less" else "Controls") }
            }
            if (state.sleepSeconds > 0) Text("Sleep timer · ${time(state.sleepSeconds * 1000)}", style = MaterialTheme.typography.bodySmall)
            if (expanded) {
                Text("${time(state.position)} / ${time(state.duration)}", style = MaterialTheme.typography.bodySmall)
                Slider(value = state.position.coerceAtMost(state.duration).toFloat(), onValueChange = { audio.seek(it.toLong()) },
                    valueRange = 0f..state.duration.coerceAtLeast(1).toFloat(), enabled = state.duration > 0)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    TextButton(onClick = { audio.skip(false) }) { Text("Previous story") }
                    TextButton(onClick = { audio.seek(state.position - 15_000) }) { Text("−15s") }
                    TextButton(onClick = { audio.seek(state.position + 15_000) }) { Text("+15s") }
                    TextButton(onClick = { audio.skip(true) }, enabled = state.queueIndex < state.queue.lastIndex) { Text("Next story") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(.75f, 1f, 1.25f, 1.5f).forEach { speed -> FilterChip(selected = state.speed == speed,
                        onClick = { audio.speed(speed) }, label = { Text("${speed}×") }) }
                }
                Text("Sleep timer", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(0, 5, 10, 20, 30).forEach { minutes ->
                        OutlinedButton(onClick = { audio.timer(minutes) }) { Text(if (minutes == 0) "Off" else "${minutes}m") }
                    }
                }
            }
        } else if (state.error == null && state.status.isNotBlank()) Text(state.status, style = MaterialTheme.typography.bodySmall)
    }
}
private fun time(ms: Long): String { val seconds = (ms / 1000).coerceAtLeast(0); return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}" }

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable internal fun GroupScreen(state: FamilyState, profile: ChildProfile, family: FamilyViewModel,
    audio: NarrationViewModel, listening: ListeningState, open: (String, StoryEntry, SavedStory) -> Unit,
    kind: GroupKind) {
    var title by remember(profile.id, kind) { mutableStateOf("") }
    var creating by remember(profile.id, kind) { mutableStateOf(false) }
    var expanded by remember(profile.id, kind) { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }
    val noun = if (kind == GroupKind.PLAYLIST) "playlist" else "collection"
    if (kind == GroupKind.COLLECTION) Heading("Collections", "${profile.name}'s stories, gathered together")
    val groups = state.library.groups.filter { it.profileId == profile.id && it.kind == kind }
    if (groups.isEmpty()) Text("Gather stories into a $noun. Playlists keep the order you choose.")
    groups.forEach { group ->
        PaperCard(group.title) {
            val resolved = state.library.resolve(group.id)
            val skipped = group.entries.size - resolved.size
            Text("${resolved.size} stories" + if (kind == GroupKind.PLAYLIST) " · ordered by you" else "")
            if (skipped > 0) Text("$skipped unavailable item(s) will be skipped.", style = MaterialTheme.typography.bodySmall)
            val first = resolved.firstOrNull { it.first.id == group.readingEntry } ?: resolved.firstOrNull()
            Button(onClick = { first?.let { open(group.id, it.first, it.second) } }, enabled = first != null) {
                Text(if (group.readingEntry != null) "Resume reading" else "Read in order")
            }
            OutlinedButton(onClick = { audio.narrateGroup(state.library, group) },
                enabled = listening.connected && !listening.preparing && resolved.isNotEmpty() && !state.saving) { Text("Narrate $noun") }
            if (BundledCatalog.isCollection(group)) {
                Text("Included collection · published order. Make a playlist for your own order.", style = MaterialTheme.typography.bodySmall)
                resolved.forEachIndexed { index, item -> TextButton(onClick = { open(group.id, item.first, item.second) }) { Text("${index + 1}. ${item.second.title}") } }
                TextButton(onClick = { deleting = group.id }, enabled = !state.saving) { Text("Remove saved collection") }
            } else {
            TextButton(onClick = { expanded = if (expanded == group.id) null else group.id }) {
                Text(if (expanded == group.id) "Close editor" else "Stories & order")
            }
            if (expanded == group.id) {
                group.entries.forEachIndexed { index, entry ->
                    val story = state.library.stories.first { it.id == entry.storyId }
                    Text("${index + 1}. ${story.title}${if (!story.approved) " · unavailable" else ""}")
                    if (story.machineTranslated) TranslationAttribution(compact = true)
                    if (story.approved) TextButton(onClick = { open(group.id, entry, story) }) { Text("Read story") }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { family.moveEntry(group.id, entry.id, -1) }, enabled = !state.saving && index > 0) { Text("↑ Up") }
                        TextButton(onClick = { family.moveEntry(group.id, entry.id, 1) }, enabled = !state.saving && index < group.entries.lastIndex) { Text("↓ Down") }
                        TextButton(onClick = { family.removeEntry(group.id, entry.id) }, enabled = !state.saving) { Text("Remove") }
                    }
                }
                Text("Add from this bookshelf", style = MaterialTheme.typography.titleSmall)
                state.library.shelf(profile.id).filter { story -> kind == GroupKind.PLAYLIST || group.entries.none { it.storyId == story.id } }.forEach { story ->
                    TextButton(onClick = { family.addToGroup(group.id, story.id) }, enabled = !state.saving && group.entries.size < 30) { Text("+ ${story.title}") }
                }
                TextButton(onClick = { deleting = group.id }, enabled = !state.saving) { Text("Delete $noun") }
            }
            }
        }
    }
    OutlinedButton(onClick = { creating = !creating }) { Text(if (creating) "Cancel new $noun" else "+ New $noun") }
    if (creating) {
        OutlinedTextField(title, { title = it.take(60) }, label = { Text("$noun name") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = { family.createGroup(profile.id, title, kind); title = ""; creating = false }, enabled = !state.saving && title.isNotBlank()) { Text("Create $noun") }
    }
    if (deleting != null) ConfirmDelete("Delete this $noun?", "Its stories stay in the bookshelf.", { deleting = null }) {
        deleting?.let(family::deleteGroup); deleting = null
    }
}
