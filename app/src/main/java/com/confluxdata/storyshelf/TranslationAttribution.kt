package com.confluxdata.storyshelf

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

@Composable internal fun TranslationAttribution(dark: Boolean = isSystemInDarkTheme(), compact: Boolean = false) {
    val uri = LocalUriHandler.current
    val artwork = if (compact) { if (dark) R.drawable.google_translate_white_short else R.drawable.google_translate_color_short }
        else if (dark) R.drawable.google_translate_white else R.drawable.google_translate_color
    Image(painterResource(artwork),
        contentDescription = "Powered by Google Translate · automatic translation",
        modifier = Modifier.height(16.dp).clickable { uri.openUri("https://translate.google.com/") })
}

@Composable internal fun TranslationSetup(state: StoryLabState, download: () -> Unit, check: () -> Unit, disable: () -> Unit) {
    Section("Marathi on this phone") {
        Text("Draft in English, then translate locally into Marathi. A Marathi-script idea is translated into English first. No story text is sent to a translation server.")
        Text("Google ML Kit collects SDK diagnostics/usage data, including device/app information and configured languages. This is separate from Drive permission and premium credits.", style = MaterialTheme.typography.bodySmall)
        Text(state.translationStatus)
        if (state.translationBusy) androidx.compose.material3.LinearProgressIndicator()
        if (!state.translationReady) androidx.compose.material3.Button(onClick = download, enabled = !state.busy && !state.translationBusy) {
            Text(if (state.translationEnabled) "Download Marathi pack on Wi-Fi" else "Enable & download Marathi · Google")
        }
        androidx.compose.material3.TextButton(onClick = check, enabled = !state.translationBusy) { Text("Check Marathi pack") }
        if (state.translationEnabled) androidx.compose.material3.TextButton(onClick = disable, enabled = !state.busy && !state.translationBusy) { Text("Turn off Marathi translation") }
        Text("Language packs are about 30 MB and stay in SDK-managed app storage. They may need downloading after reinstall. Google manages download progress; a request may continue in the background.", style = MaterialTheme.typography.bodySmall)
        TranslationAttribution()
        val uri = LocalUriHandler.current
        androidx.compose.material3.TextButton(onClick = { uri.openUri("https://developers.google.com/ml-kit/android-data-disclosure") }) { Text("Google SDK data disclosure") }
        Text("Automatic translations can contain errors. Google provides no translation warranties, including accuracy or reliability. Check important wording before relying on it.", style = MaterialTheme.typography.bodySmall)
        androidx.compose.material3.TextButton(onClick = { uri.openUri("https://docs.cloud.google.com/translate/attribution#disclaimer") }) { Text("Google translation notice") }
    }
}
