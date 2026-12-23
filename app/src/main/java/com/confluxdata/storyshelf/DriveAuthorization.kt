package com.confluxdata.storyshelf

/** Display only a status code and curated guidance, never token/exception payloads. */
object DriveAuthorization {
    fun message(code: Int? = null, cancelled: Boolean = false): String {
        val prefix = code?.let { "Google authorization error $it. " } ?: ""
        val help = when (code) {
            10 -> "This APK is not correctly registered with Google. Register its exact package and signing SHA-1 in an Android OAuth client, enable Drive API, and add your account as a test user. Retrying alone will not fix registration."
            7 -> "A network error prevented connection. Check internet access and retry."
            15 -> "Google authorization timed out. Check your connection and retry."
            16, 12501 -> "Google authorization was cancelled. You can connect again when ready."
            12500 -> "Google could not complete authorization. Check the Android OAuth registration, consent/test-user setup and account restrictions."
            else -> if (cancelled) "Google authorization closed without granting access. If you saw an error on Google's screen, keep its code. Check OAuth registration and the test-user account."
                else "Google Drive did not grant access. Check Play services, Android OAuth registration and the test-user account, then reconnect."
        }
        return prefix + help + " Your local library is unchanged."
    }
}
