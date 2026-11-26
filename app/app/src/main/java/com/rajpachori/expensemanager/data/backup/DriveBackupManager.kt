package com.rajpachori.expensemanager.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.rajpachori.expensemanager.data.storage.TransactionCodec
import com.rajpachori.expensemanager.model.Transaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DriveBackupState(
    val linked: Boolean = false,
    val lastSavedAtMillis: Long? = null,
    val lastError: String? = null,
)

/**
 * Writes the same JSON snapshot to a user-selected document (typically a file in
 * Google Drive) after each repository change. The URI comes from the Storage Access
 * Framework, so no Google Cloud OAuth client is needed.
 *
 * Android keeps the persisted URI grant across restarts but revokes it on uninstall;
 * the user re-links the existing file once after a reinstall (D28).
 */
class DriveBackupManager(
    context: Context,
    private val snapshotProvider: suspend () -> List<Transaction>,
) {
    private val appContext = context.applicationContext
    private val preferences =
        appContext.getSharedPreferences("drive_backup", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pendingWrite: Job? = null

    private val _state = MutableStateFlow(DriveBackupState())
    val state: StateFlow<DriveBackupState> = _state.asStateFlow()

    init {
        val saved = savedUri()
        if (saved != null && !hasWritePermission(saved)) {
            preferences.edit().remove(KEY_URI).apply()
        }
        _state.value = DriveBackupState(
            linked = savedUri() != null,
            lastSavedAtMillis = preferences.getLong(KEY_LAST_SAVED, 0L).takeIf { it > 0 },
        )
    }

    /** Schedules one write shortly after startup so edits made offline catch up. */
    fun start() {
        if (savedUri() != null) scheduleWrite(0)
    }

    /** True until the one-time first-run prompt has been shown (or skipped). */
    fun shouldPrompt(): Boolean = !preferences.getBoolean(KEY_PROMPTED, false)

    fun markPrompted() {
        preferences.edit().putBoolean(KEY_PROMPTED, true).apply()
    }

    fun link(uri: Uri): Boolean {
        if (!takeWritePermission(uri)) {
            _state.value = _state.value.copy(
                lastError = "Android did not grant permanent access to that file.",
            )
            return false
        }
        preferences.edit().putString(KEY_URI, uri.toString()).apply()
        _state.value = DriveBackupState(linked = true)
        return true
    }

    fun linkAndWrite(uri: Uri): Boolean {
        if (!link(uri)) return false
        scope.launch { writeNowInternal() }
        return true
    }

    fun unlink() {
        pendingWrite?.cancel()
        preferences.edit().remove(KEY_URI).apply()
        _state.value = DriveBackupState()
    }

    fun scheduleWrite(delayMillis: Long = 1_500) {
        if (savedUri() == null) return
        pendingWrite?.cancel()
        pendingWrite = scope.launch {
            delay(delayMillis)
            writeNowInternal()
        }
    }

    suspend fun writeNow(): Boolean = withContext(Dispatchers.IO) { writeNowInternal() }

    private suspend fun writeNowInternal(): Boolean {
        val uri = savedUri() ?: return false
        return runCatching {
            val json = TransactionCodec.encode(snapshotProvider())
            val stream = runCatching {
                appContext.contentResolver.openOutputStream(uri, "wt")
            }.getOrNull() ?: appContext.contentResolver.openOutputStream(uri, "w")
            stream?.use { output ->
                output.write(json.toByteArray(Charsets.UTF_8))
                output.flush()
            } ?: error("No output stream for $uri")

            preferences.edit()
                .putLong(KEY_LAST_SAVED, System.currentTimeMillis())
                .remove(KEY_LAST_ERROR)
                .apply()
            _state.value = _state.value.copy(
                linked = true,
                lastSavedAtMillis = System.currentTimeMillis(),
                lastError = null,
            )
            true
        }.getOrElse { failure ->
            preferences.edit()
                .putString(KEY_LAST_ERROR, failure.message.orEmpty())
                .apply()
            _state.value = _state.value.copy(
                linked = true,
                lastError = "Last backup failed. Will retry on the next change.",
            )
            false
        }
    }

    private fun savedUri(): Uri? = preferences.getString(KEY_URI, null)?.let(Uri::parse)

    private fun hasWritePermission(uri: Uri): Boolean =
        appContext.contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isWritePermission
        }

    private fun takeWritePermission(uri: Uri): Boolean {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        return hasWritePermission(uri)
    }

    private companion object {
        const val KEY_URI = "linked_uri"
        const val KEY_LAST_SAVED = "last_saved"
        const val KEY_LAST_ERROR = "last_error"
        const val KEY_PROMPTED = "prompted"
    }
}
