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
@Composable internal fun ListeningControls(state: ListeningState, audio: NarrationViewModel) {
    var expanded by remember { mutableStateOf(false) }
    if (!state.hasAudio && !state.preparing && state.error == null && state.status.isBlank()) return
    Column(Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        if (state.preparing) {
            Text(state.status, style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(Modifier.fillMaxWidth())
            TextButton(onClick = audio::cancelPreparation) { Text("Cancel audio preparation") }
        } else if (state.hasAudio) {
            Text(state.title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = audio::toggle) { Text(if (state.playing) "Pause" else "Play") }
                OutlinedButton(onClick = audio::stop) { Text("Stop") }
                TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Less" else "Controls") }
            }
            if (state.sleepSeconds > 0) Text("Sleep timer · ${time(state.sleepSeconds * 1000)}", style = MaterialTheme.typography.bodySmall)
            if (expanded) {
                Text("Section ${time(state.position)} / ${time(state.duration)}", style = MaterialTheme.typography.bodySmall)
                Slider(value = state.position.coerceAtMost(state.duration).toFloat(), onValueChange = { audio.seek(it.toLong()) },
                    valueRange = 0f..state.duration.coerceAtLeast(1).toFloat(), enabled = state.duration > 0)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    TextButton(onClick = { audio.skip(false) }) { Text("Previous section") }
                    TextButton(onClick = { audio.seek(state.position - 15_000) }) { Text("−15s") }
                    TextButton(onClick = { audio.seek(state.position + 15_000) }) { Text("+15s") }
                    TextButton(onClick = { audio.skip(true) }) { Text("Next section") }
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
    audio: NarrationViewModel, listening: ListeningState, open: (String, StoryEntry, SavedStory) -> Unit) {
    var title by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(GroupKind.PLAYLIST) }
    var expanded by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }
    Text("Collections & playlists", style = MaterialTheme.typography.headlineMedium)
    Text("${profile.name}'s stories, gathered together")
    if (state.parent) {
        OutlinedTextField(title, { title = it.take(60) }, label = { Text("Collection or playlist name") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { GroupKind.entries.forEach { type ->
            FilterChip(selected = kind == type, onClick = { kind = type }, label = { Text(if (type == GroupKind.PLAYLIST) "Playlist" else "Collection") })
        } }
        Button(onClick = { family.createGroup(profile.id, title, kind); title = "" }, enabled = !state.saving && title.isNotBlank()) { Text("Create") }
    }
    val groups = state.library.groups.filter { it.profileId == profile.id }
    if (groups.isEmpty()) Text("A parent can gather approved stories into collections or ordered playlists here.")
    groups.forEach { group ->
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val resolved = state.library.resolve(group.id)
                val skipped = group.entries.size - resolved.size
                Text(group.title, style = MaterialTheme.typography.titleLarge)
                Text("${if (group.kind == GroupKind.PLAYLIST) "Playlist" else "Collection"} · ${resolved.size} ready")
                if (skipped > 0) Text("$skipped item(s) need parent review and will be skipped.", style = MaterialTheme.typography.bodySmall)
                val first = resolved.firstOrNull { it.first.id == group.readingEntry } ?: resolved.firstOrNull()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { first?.let { open(group.id, it.first, it.second) } }, enabled = first != null) { Text(if (group.readingEntry != null) "Resume reading" else "Read") }
                    OutlinedButton(onClick = { audio.narrateGroup(state.library, group) }, enabled = listening.connected && !listening.preparing && resolved.isNotEmpty() && !state.saving) { Text("Narrate") }
                }
                TextButton(onClick = { expanded = if (expanded == group.id) null else group.id }) { Text(if (expanded == group.id) "Hide stories" else "Show stories") }
                if (expanded == group.id) {
                    if (state.parent) group.entries.forEachIndexed { index, entry ->
                        val story = state.library.stories.first { it.id == entry.storyId }
                        Text("${index + 1}. ${story.title}${if (!story.approved) " · needs review" else ""}")
                        Row(Modifier.horizontalScroll(rememberScrollState())) {
                            TextButton(onClick = { family.moveEntry(group.id, entry.id, -1) }, enabled = !state.saving && index > 0) { Text("Move up") }
                            TextButton(onClick = { family.moveEntry(group.id, entry.id, 1) }, enabled = !state.saving && index < group.entries.lastIndex) { Text("Move down") }
                            TextButton(onClick = { family.removeEntry(group.id, entry.id) }, enabled = !state.saving) { Text("Remove") }
                        }
                    } else resolved.forEach { (entry, story) -> TextButton(onClick = { open(group.id, entry, story) }) { Text(story.title) } }
                    if (state.parent) {
                        Text("Add an approved story", style = MaterialTheme.typography.titleSmall)
                        state.library.shelf(profile.id).filter { story -> group.kind == GroupKind.PLAYLIST || group.entries.none { it.storyId == story.id } }.forEach { story ->
                            TextButton(onClick = { family.addToGroup(group.id, story.id) }, enabled = !state.saving && group.entries.size < 30) { Text("+ ${story.title}") }
                        }
                        TextButton(onClick = { deleting = group.id }) { Text("Delete ${if (group.kind == GroupKind.PLAYLIST) "playlist" else "collection"}") }
                    }
                }
            }
        }
    }
    if (deleting != null) AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Delete this collection?") },
        text = { Text("Its stories stay in the bookshelf.") },
        confirmButton = { TextButton(onClick = { deleting?.let(family::deleteGroup); deleting = null }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { deleting = null }) { Text("Keep") } })
}
