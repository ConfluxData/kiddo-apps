package com.confluxdata.storyshelf

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable internal fun DriveScreen(state: DriveState, family: FamilyState, hasUndo: Boolean,
    blocked: Boolean, connect: () -> Unit, drive: DriveViewModel, preview: (DriveBackup) -> Unit,
    undo: () -> Unit, restore: (RestorePreview) -> Unit) {
    Heading("Storage & Google Drive", "Your library, with an offline copy")
    PaperCard("On this device") { Text("Stories, profiles and ordinary settings always save here first. No folder selection is needed.") }
    PaperCard("Google Drive") {
        Text("Connect to save private app-data snapshots in your Google account. They are visible inside StoryShelf, not as a normal Drive folder.")
        Text("After connecting, changes save automatically while the app is running. Offline changes stay here until a successful save. Model files, audio and credentials stay on this device.", style = MaterialTheme.typography.bodySmall)
        Text(state.status)
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        var setupDetails by rememberSaveable { mutableStateOf(false) }
        TextButton(onClick = { setupDetails = !setupDetails }) { Text(if (setupDetails) "Hide connection setup" else "Connection setup & app identity") }
        if (setupDetails) {
            val context = LocalContext.current
            val identity = remember(context) { driveAppIdentity(context) }
            Text("Drive needs a one-time Google Cloud setup by the app developer. Enable Drive API, configure the consent screen/test users and register this APK's identity as an Android OAuth client. A new test APK may have a different certificate.", style = MaterialTheme.typography.bodySmall)
            SelectionContainer { Text(identity, style = MaterialTheme.typography.bodySmall) }
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (!state.connected) Button(onClick = connect, enabled = !blocked && !state.busy, modifier = Modifier.fillMaxWidth()) {
            Text(if (state.enabled) "Reconnect Google Drive" else "Connect Google Drive")
        }
        if (state.connected) {
            if (state.choiceRequired) Text("Another Drive copy exists. Saving creates a new version and keeps every existing backup. Reloading first shows a replacement preview.")
            Button(onClick = { drive.save() }, enabled = !state.busy && !family.saving, modifier = Modifier.fillMaxWidth()) { Text("Save to Drive now") }
            OutlinedButton(onClick = drive::refresh, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) { Text("Reload from Drive · show backups") }
            Text(if (state.dirty) "Local changes are waiting to save." else "Current changes are saved to Drive.", style = MaterialTheme.typography.bodySmall)
        }
        if (state.enabled) TextButton(onClick = drive::disconnect, enabled = !family.saving && !state.busy) { Text("Disconnect · keep local library") }
        Text("Disconnect stops saving on this device. Existing snapshots remain. Google permission can be revoked in your Google account settings.", style = MaterialTheme.typography.bodySmall)
    }
    if (state.backups.isNotEmpty()) {
        Text("Drive backups · newest first", style = MaterialTheme.typography.titleLarge)
        state.backups.forEach { backup -> OutlinedButton(onClick = { preview(backup) },
            enabled = !blocked && !state.busy, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) { Text(backup.modified); Text("${backup.bytes / 1024} KB · preview before reload", style = MaterialTheme.typography.bodySmall) }
            Text("›")
        } }
        Text("Up to 20 recent snapshots shown. Older backups are preserved; snapshots use your Drive storage quota.", style = MaterialTheme.typography.bodySmall)
    }
    if (hasUndo) OutlinedButton(onClick = undo, enabled = !blocked && !state.busy) { Text("Undo last reload · preview previous local copy") }
    state.preview?.let { pending ->
        AlertDialog(onDismissRequest = { if (!family.saving) drive.dismissPreview() }, title = { Text("Reload this backup?") },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(pending.label)
                Text("${pending.remote.library.profiles.size} profiles · ${pending.remote.library.stories.size} stories · ${pending.remote.library.groups.size} playlists/collections")
                Text("This replaces the current local library and ordinary settings, including local changes not in this backup. A previous local copy is saved for Undo last reload. The three-profile limit and content checks still apply.")
                family.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            } }, confirmButton = { TextButton(onClick = { restore(pending) }, enabled = !blocked && !family.saving) { Text("Reload backup") } },
            dismissButton = { TextButton(onClick = drive::dismissPreview, enabled = !family.saving) { Text("Keep current library") } })
    }
}
