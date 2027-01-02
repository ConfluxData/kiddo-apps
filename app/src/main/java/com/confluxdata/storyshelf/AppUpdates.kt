package com.confluxdata.storyshelf

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI

data class AppRelease(val versionCode: Long, val versionName: String, val catalogVersion: String, val url: String)
object UpdateManifest {
    fun parse(text: String, installedCode: Long): AppRelease? {
        require(text.toByteArray(Charsets.UTF_8).size <= 8192)
        val d = JSONObject(text)
        require(d.getInt("schemaVersion") == 1 && d.getString("packageName") == "com.confluxdata.storyshelf")
        val rawCode = d.get("versionCode"); require(rawCode is Int || rawCode is Long)
        val code = (rawCode as Number).toLong(); require(code in 1..2_100_000_000L)
        val name = d.getString("versionName"); require(Regex("[0-9]+(?:\\.[0-9]+){1,3}").matches(name))
        val catalog = d.getString("catalogVersion"); require(Regex("20\\d{2}\\.(0[1-9]|1[0-2])\\.[1-9]\\d{0,2}").matches(catalog))
        val url = d.getString("downloadUrl"); val parsed = URI(url)
        require(parsed.scheme == "https" && parsed.host == "github.com" && parsed.rawQuery == null && parsed.rawFragment == null && parsed.userInfo == null && parsed.port == -1)
        require(Regex("/ConfluxData/kiddo-apps/releases/tag/bookbunny-v[0-9.]+-[0-9]+").matches(parsed.rawPath))
        require(Regex("[a-f0-9]{64}").matches(d.getString("apkSha256")))
        return if (code > installedCode) AppRelease(code, name, catalog, url) else null
    }
}
data class UpdateState(val automatic: Boolean = false, val checking: Boolean = false, val message: String? = null, val available: AppRelease? = null)
class AppUpdates(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("bookbunny-updates", 0)
    private val mutable = MutableStateFlow(UpdateState(automatic = prefs.getBoolean("automatic", false)))
    val state = mutable.asStateFlow()
    fun automatic(enabled: Boolean) {
        prefs.edit().putBoolean("automatic", enabled).apply()
        mutable.value = mutable.value.copy(automatic = enabled)
        if (enabled) check()
    }
    fun opened() {
        if (mutable.value.automatic && System.currentTimeMillis() - prefs.getLong("checked", 0) > 24 * 60 * 60 * 1000L) check()
    }
    fun check() {
        if (mutable.value.checking) return
        mutable.value = mutable.value.copy(checking = true, message = null)
        viewModelScope.launch {
            try {
                val release = withContext(Dispatchers.IO) {
                    val connection = URI(BuildConfig.UPDATE_MANIFEST_URL).toURL().openConnection() as HttpURLConnection
                    connection.instanceFollowRedirects = false; connection.connectTimeout = 8000; connection.readTimeout = 8000
                    connection.setRequestProperty("Accept", "application/json")
                    try {
                        if (connection.responseCode == 404) return@withContext null
                        require(connection.responseCode == 200)
                        val data = connection.inputStream.use { it.readNBytes(8193) }; require(data.size <= 8192)
                        val text = Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(data)).toString()
                        val installed = getApplication<Application>().packageManager.getPackageInfo(getApplication<Application>().packageName, 0).longVersionCode
                        UpdateManifest.parse(text, installed)
                    } finally { connection.disconnect() }
                }
                prefs.edit().putLong("checked", System.currentTimeMillis()).apply()
                mutable.value = mutable.value.copy(available = release, message = if (release == null) "No newer app update is currently listed." else "New stories or app improvements are available.")
            } catch (_: Exception) {
                mutable.value = mutable.value.copy(message = "Couldn't check for updates. Keep reading offline and try again later.")
            } finally { mutable.value = mutable.value.copy(checking = false) }
        }
    }
}
