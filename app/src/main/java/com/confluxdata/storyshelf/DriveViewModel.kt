package com.confluxdata.storyshelf

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class RestorePreview(val remote: DriveSnapshot, val localFingerprint: String, val label: String)
data class DriveState(
    val enabled: Boolean = false, val connected: Boolean = false, val busy: Boolean = false,
    val dirty: Boolean = true, val choiceRequired: Boolean = false,
    val status: String = "Saved on this device automatically.", val error: String? = null,
    val backups: List<DriveBackup> = emptyList(), val preview: RestorePreview? = null,
)

/** Token is memory-only. Automatic operations never launch account/consent UI. */
class DriveViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("drive-storage", Application.MODE_PRIVATE)
    private val mutable = MutableStateFlow(DriveState(enabled = prefs.getBoolean("enabled", false)))
    val state = mutable.asStateFlow()
    private val api = DriveApi()
    private var family: FamilyViewModel? = null
    private var token: String? = null
    private var operation: Job? = null
    private var auto: Job? = null
    private var savedFingerprint: String? = null
    private var lastRemote: String? = null
    private var lastAuto = 0L
    private var epoch = 0L
    init {
        viewModelScope.launch { while (isActive) { delay(60_000); localChanged() } }
    }
    fun attach(value: FamilyViewModel) { family = value }
    fun authorizing(): Boolean {
        if (mutable.value.busy) return false
        auto?.cancel(); token = null; epoch++
        mutable.value = mutable.value.copy(connected = false, busy = true, preview = null, backups = emptyList(), error = null, status = "Waiting for Google permission…")
        return true
    }
    fun authorizationFailed(cancelled: Boolean = false, needsSetup: Boolean = false) {
        token = null
        mutable.value = mutable.value.copy(connected = false, busy = false,
            status = "Local storage is active. Drive changes are pending.",
            error = when { cancelled -> "Google Drive wasn't connected. Your local library is unchanged."
                needsSetup -> "Google Drive needs its one-time setup: enable Drive API and register this app's package/signing certificate in Google Cloud."
                else -> "Reconnect Google Drive to grant access. Google Play services and the app's OAuth setup must be available." })
    }
    fun authorized(result: AuthorizationResult) {
        val access = result.accessToken
        if (access.isNullOrBlank() || DriveApi.SCOPE !in result.grantedScopes) { authorizationFailed(); return }
        token = access
        prefs.edit().putBoolean("enabled", true).apply()
        mutable.value = mutable.value.copy(enabled = true, connected = true, busy = false, error = null, status = "Checking existing Drive snapshots…")
        runOperation { session ->
            val backups = withContext(Dispatchers.IO) { api.list(session) }
            lastRemote = backups.firstOrNull()?.id
            val known = prefs.getString("last-remote", null)
            savedFingerprint = if (known != null && known == lastRemote) prefs.getString("saved-fingerprint", null) else null
            val needsChoice = backups.isNotEmpty() && known != lastRemote
            mutable.value = mutable.value.copy(backups = backups, choiceRequired = needsChoice,
                status = if (needsChoice) "Existing Drive data found. Reload a backup or save this device as a new version."
                    else "Drive connected. Local changes will be saved as new snapshots.")
        }
    }
    fun localChanged() {
        mutable.value = mutable.value.copy(dirty = true)
        if (!mutable.value.enabled || !mutable.value.connected || mutable.value.choiceRequired || mutable.value.preview != null) return
        auto?.cancel()
        auto = viewModelScope.launch {
            val remaining = (60_000 - (android.os.SystemClock.elapsedRealtime() - lastAuto)).coerceAtLeast(2_000)
            delay(remaining)
            if (!mutable.value.busy) save(automatic = true)
        }
    }
    fun save(automatic: Boolean = false) {
        if (automatic && (mutable.value.choiceRequired || mutable.value.preview != null)) return
        runOperation { session ->
            if (automatic) lastAuto = android.os.SystemClock.elapsedRealtime()
            val owner = family ?: error("The local library is not ready.")
            check(owner.state.value.ready && !owner.state.value.saving) { "Wait for the local save to finish, then retry Drive." }
            val snapshot = withContext(Dispatchers.IO) { owner.snapshot() }
            val fingerprint = withContext(Dispatchers.IO) { DriveSnapshotCodec.fingerprint(snapshot) }
            if (automatic && fingerprint == savedFingerprint) { mutable.value = mutable.value.copy(dirty = false); return@runOperation }
            val latest = withContext(Dispatchers.IO) { api.list(session) }
            if (automatic && latest.firstOrNull()?.id != lastRemote) {
                mutable.value = mutable.value.copy(backups = latest, choiceRequired = true,
                    status = "Drive changed elsewhere. Reload it or save this device as a separate new version.")
                return@runOperation
            }
            val saved = withContext(Dispatchers.IO) { api.save(session, DriveSnapshotCodec.encode(snapshot)) }
            savedFingerprint = fingerprint; lastRemote = saved.id
            prefs.edit().putString("last-remote", saved.id).putString("saved-fingerprint", fingerprint).apply()
            lastAuto = android.os.SystemClock.elapsedRealtime()
            val same = withContext(Dispatchers.IO) { fingerprint == DriveSnapshotCodec.fingerprint(owner.snapshot()) }
            mutable.value = mutable.value.copy(dirty = !same, choiceRequired = false,
                backups = (listOf(saved) + latest).take(20),
                status = if (same) "Saved to Google Drive. An offline copy remains on this device."
                    else "Snapshot saved. More recent local changes are waiting to save.")
        }
    }
    fun refresh() = runOperation { session ->
        val backups = withContext(Dispatchers.IO) { api.list(session) }
        val changed = backups.firstOrNull()?.id != lastRemote
        mutable.value = mutable.value.copy(backups = backups, choiceRequired = mutable.value.choiceRequired || changed,
            status = if (backups.isEmpty()) "No Drive snapshots yet. Save this device to create one."
                else "Choose a backup to preview before reloading. The latest 20 versions are shown.")
    }
    fun preview(backup: DriveBackup) = runOperation { session ->
        val owner = family ?: error("Local library unavailable.")
        check(!owner.state.value.saving) { "Wait for the local save to finish." }
        val before = withContext(Dispatchers.IO) { DriveSnapshotCodec.fingerprint(owner.snapshot()) }
        val snapshot = withContext(Dispatchers.IO) { api.load(session, backup) }
        // Check restore eligibility/limits before presenting the replacement confirmation.
        withContext(Dispatchers.IO) { DriveSnapshotCodec.forRestore(snapshot, owner.state.value.library) }
        mutable.value = mutable.value.copy(preview = RestorePreview(snapshot, before, backup.modified),
            status = "Backup downloaded. Nothing on this device has been replaced.")
    }
    fun previewUndo() {
        if (mutable.value.busy) return
        val owner = family ?: return
        mutable.value = mutable.value.copy(busy = true, error = null)
        operation = viewModelScope.launch {
            try {
                val preview = withContext(Dispatchers.IO) { RestorePreview(owner.previousSnapshot(), DriveSnapshotCodec.fingerprint(owner.snapshot()), "Before the last reload") }
                mutable.value = mutable.value.copy(preview = preview)
            } catch (_: Exception) { mutable.value = mutable.value.copy(error = "The previous local copy couldn't be opened; current stories are unchanged.") }
            finally { mutable.value = mutable.value.copy(busy = false) }
        }
    }
    fun dismissPreview() { mutable.value = mutable.value.copy(preview = null) }
    fun restored() {
        savedFingerprint = null
        lastRemote = mutable.value.backups.firstOrNull()?.id ?: lastRemote
        mutable.value = mutable.value.copy(preview = null, choiceRequired = false, dirty = true,
            status = "Backup reloaded. The previous local copy is available with Undo last reload.")
        localChanged()
    }
    fun disconnect() {
        epoch++; auto?.cancel(); operation?.cancel(); token = null; savedFingerprint = null; lastRemote = null
        prefs.edit().putBoolean("enabled", false).remove("last-remote").remove("saved-fingerprint").apply()
        mutable.value = DriveState(status = "Drive disconnected. Your local library and existing Drive backups are kept.")
    }
    private fun runOperation(block: suspend (String) -> Unit) {
        val session = token
        if (session == null) { authorizationFailed(); return }
        if (mutable.value.busy) return
        val started = epoch
        mutable.value = mutable.value.copy(busy = true, error = null)
        operation = viewModelScope.launch {
            try { withTimeout(120_000) { block(session) } }
            catch (_: CancellationException) { if (started == epoch) mutable.value = mutable.value.copy(status = "Drive operation stopped. Your local library is safe.") }
            catch (e: Exception) {
                if (e is DriveAccessExpired) {
                    Identity.getAuthorizationClient(getApplication<Application>()).clearToken(ClearTokenRequest.builder().setToken(session).build())
                    token = null
                }
                mutable.value = mutable.value.copy(connected = token != null, dirty = true,
                    error = if (e is java.io.IOException) "Drive is offline or unavailable. Changes are kept on this device; tap Save to Drive to retry."
                        else e.message ?: "Drive failed. Your local library is safe.")
            } finally { if (started == epoch) mutable.value = mutable.value.copy(busy = false) }
        }
    }
}
