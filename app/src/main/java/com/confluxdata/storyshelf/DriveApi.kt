package com.confluxdata.storyshelf

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.URLEncoder
import java.util.UUID
import javax.net.ssl.HttpsURLConnection

data class DriveBackup(val id: String, val name: String, val modified: String, val bytes: Long)
class DriveAccessExpired : IllegalStateException("Drive access expired or was revoked. Reconnect Google Drive; your local library is safe.")

class DriveApi {
    companion object { const val SCOPE = "https://www.googleapis.com/auth/drive.appdata" }
    suspend fun list(token: String): List<DriveBackup> {
        val query = URLEncoder.encode("trashed = false and appProperties has { key='storyshelfSnapshot' and value='1' }", "UTF-8")
        val json = JSONObject(String(request("GET", "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&q=$query&orderBy=modifiedTime%20desc&pageSize=20&fields=files(id,name,modifiedTime,size)", token), Charsets.UTF_8))
        val rows = json.getJSONArray("files")
        return (0 until rows.length()).map { i -> rows.getJSONObject(i).let {
            DriveBackup(it.getString("id"), it.getString("name"), it.getString("modifiedTime"), it.optString("size", "0").toLongOrNull() ?: 0)
        } }
    }
    suspend fun save(token: String, bytes: ByteArray): DriveBackup {
        require(bytes.size <= DriveSnapshotCodec.MAX_BYTES)
        val boundary = "storyshelf-${UUID.randomUUID()}"
        val name = "storyshelf-${java.time.Instant.now()}-${UUID.randomUUID()}.json"
        val metadata = JSONObject().put("name", name).put("mimeType", "application/json")
            .put("parents", org.json.JSONArray().put("appDataFolder"))
            .put("appProperties", JSONObject().put("storyshelfSnapshot", "1"))
        val body = ByteArrayOutputStream().apply {
            write("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$metadata\r\n--$boundary\r\nContent-Type: application/json\r\n\r\n".toByteArray(Charsets.UTF_8))
            write(bytes); write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
        }.toByteArray()
        val json = JSONObject(String(request("POST", "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,modifiedTime,size", token, body, "multipart/related; boundary=$boundary"), Charsets.UTF_8))
        return DriveBackup(json.getString("id"), json.getString("name"), json.getString("modifiedTime"), bytes.size.toLong())
    }
    suspend fun load(token: String, backup: DriveBackup): DriveSnapshot {
        require(backup.id.matches(Regex("[A-Za-z0-9_-]{1,200}")) && backup.bytes in 1..DriveSnapshotCodec.MAX_BYTES.toLong()) { "This Drive backup has an unsupported size or ID." }
        return DriveSnapshotCodec.decode(request("GET", "https://www.googleapis.com/drive/v3/files/${backup.id}?alt=media", token, limit = DriveSnapshotCodec.MAX_BYTES))
    }
    private suspend fun request(method: String, url: String, token: String, body: ByteArray? = null,
        contentType: String = "application/json", limit: Int = 512_000): ByteArray {
        currentCoroutineContext().ensureActive()
        val uri = URI(url)
        require(uri.scheme == "https" && uri.host == "www.googleapis.com")
        val connection = uri.toURL().openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15_000; connection.readTimeout = 30_000
            connection.requestMethod = method
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")
            if (body != null) {
                connection.doOutput = true; connection.setRequestProperty("Content-Type", contentType)
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use { out ->
                    var offset = 0
                    while (offset < body.size) {
                        currentCoroutineContext().ensureActive()
                        val count = minOf(32_768, body.size - offset); out.write(body, offset, count); offset += count
                    }
                }
            }
            val code = connection.responseCode
            if (code == 401) throw DriveAccessExpired()
            check(code in 200..299) { when (code) {
                403 -> "Drive permission, API setup or storage quota needs attention. Check setup and reconnect; local stories are safe."
                404 -> "That Drive backup is no longer available. Refresh the backup list."
                429 -> "Drive is busy. Wait and tap Save to Drive again."
                else -> "Drive couldn't complete the request (HTTP $code). Local stories are safe."
            } }
            return connection.inputStream.use { input ->
                val out = ByteArrayOutputStream(); val buffer = ByteArray(32_768)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = input.read(buffer); if (count < 0) break
                    require(out.size() + count <= limit) { "Drive returned more data than this app can safely open." }
                    out.write(buffer, 0, count)
                }
                out.toByteArray()
            }
        } finally { connection.disconnect() }
    }
}
