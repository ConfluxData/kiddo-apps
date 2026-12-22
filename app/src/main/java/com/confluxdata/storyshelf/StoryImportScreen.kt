package com.confluxdata.storyshelf

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable internal fun StoryImportScreen(saving: Boolean, existing: SavedStory?,
    save: (String, String, StoryLanguage) -> Unit, cancel: () -> Unit) {
    // Text stays out of saved-instance state; the clipboard is read only through the user's paste action.
    var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var text by remember(existing?.id) { mutableStateOf(existing?.text.orEmpty()) }
    var language by remember(existing?.id) { mutableStateOf(existing?.language) }
    var pasteError by remember { mutableStateOf<String?>(null) }
    Text(if (existing == null) "Bring your story" else "Edit your story", style = MaterialTheme.typography.titleLarge)
    Text("Paste a story, choose its language and save it to this bookshelf. You can read or narrate it later.")
    Text("No story model or premium credits needed.", style = MaterialTheme.typography.bodySmall)
    OutlinedTextField(title, {
        if (it.length <= 100) { title = it; pasteError = null }
        else pasteError = "Use up to 100 characters. Your previous title was kept."
    }, label = { Text("Story title") }, singleLine = true, enabled = !saving,
        supportingText = { Text("${title.length}/100") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(text, {
        if (it.length <= StoryPolicy.MAX_PASTED_STORY) { text = it; pasteError = null }
        else pasteError = "That paste exceeds 100,000 characters. Your previous text was kept."
    }, label = { Text("Story text") }, placeholder = { Text("Paste your story here…") },
        minLines = 8, maxLines = 14, enabled = !saving,
        supportingText = { Text("${text.length}/100,000 characters") }, modifier = Modifier.fillMaxWidth())
    LanguageChoice(language, generating = false, enabled = !saving) { language = it }
    Text("Choose the language already used in the text. Import keeps your words as they are.", style = MaterialTheme.typography.bodySmall)
    pasteError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Button(onClick = { language?.let { save(title, text, it) } },
        enabled = !saving && pasteError == null && language != null && title.isNotBlank() && text.isNotBlank(),
        modifier = Modifier.fillMaxWidth()) { Text("Save to bookshelf") }
    TextButton(onClick = cancel, enabled = !saving) { Text("Back to bookshelf") }
}
