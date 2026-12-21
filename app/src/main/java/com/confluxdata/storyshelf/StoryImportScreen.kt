package com.confluxdata.storyshelf

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable internal fun StoryImportScreen(saving: Boolean, save: (String, String, Boolean) -> Unit, cancel: () -> Unit) {
    // Keep pasted text out of saved-instance state; never read the clipboard without a user paste action.
    var title by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var confirmed by remember { mutableStateOf(false) }
    var pasteError by remember { mutableStateOf<String?>(null) }
    Text("Paste your story, save it for parent review, then approve it for the bookshelf. You can narrate it later.")
    Text("No story model or download is needed.", style = MaterialTheme.typography.bodySmall)
    OutlinedTextField(title, {
        if (it.length <= 100) { title = it; pasteError = null }
        else pasteError = "The title is too long. Use up to 100 characters; the previous title was kept."
    }, label = { Text("Story title") }, singleLine = true, enabled = !saving,
        supportingText = { Text("${title.length}/100") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(text, {
        if (it.length <= StoryPolicy.MAX_PASTED_STORY) { text = it; pasteError = null }
        else pasteError = "That paste exceeds 100,000 characters. Paste a shorter story; the previous text was kept."
    }, label = { Text("Paste story text") }, minLines = 8, maxLines = 14, enabled = !saving,
        supportingText = { Text("${text.length}/100,000 characters · English") }, modifier = Modifier.fillMaxWidth())
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = confirmed, onCheckedChange = { confirmed = it }, enabled = !saving)
        Text("This story is in English.", style = MaterialTheme.typography.bodyMedium)
    }
    Text("Other import languages aren't supported yet. Pasted text stays on this device and is never sent to a model.", style = MaterialTheme.typography.bodySmall)
    pasteError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Button(onClick = { save(title, text, confirmed) }, enabled = !saving && pasteError == null && confirmed && title.isNotBlank() && text.isNotBlank(),
        modifier = Modifier.fillMaxWidth()) { Text("Save for parent review") }
    TextButton(onClick = cancel, enabled = !saving) { Text("Back to bookshelf") }
}
