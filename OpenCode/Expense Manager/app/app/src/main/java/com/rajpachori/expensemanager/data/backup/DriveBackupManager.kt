package com.rajpachori.expensemanager.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import com.rajpachori.expensemanager.data.export.XlsxWriter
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class DriveBackupState(
    val linked: Boolean = false,
    val lastSavedAtMillis: Long? = null,
    val lastError: String? = null
)

/**
 * Writes an Excel copy of every transaction to a user-selected document (typically a
 * file in Google Drive) after each repository change. The URI comes from the Storage
 * Access Framework, so no Google Cloud OAuth client is needed (D60).
 *
 * The file is backup-only: restoring data uses Import Transactions or Bulk. A hidden
 * JSON restore remains available for older snapshots. Android keeps the persisted URI
 * grant across restarts but revokes it on uninstall; the user re-links the file once
 * after a reinstall.
 */
class DriveBackupManager(
    context: Context,
    private val snapshotProvider: suspend () -> List<Transaction>,
    /** The account name each row is written under (D88); null falls back to the instrument. */
    private val accountLabel: (Transaction) -> String? = { null }
) {
    private val appContext = context.applicationContext
    private val preferences =
        appContext.getSharedPreferences("drive_backup", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()
    private var pendingWrite: Job? = null

    @Volatile
    private var writesHeld = false

    private val _state = MutableStateFlow(DriveBackupState())
    val state: StateFlow<DriveBackupState> = _state.asStateFlow()

    init {
        val saved = savedUri()
        // v0.14.0 switched the linked file from JSON to XLSX. An old link would be
        // overwritten with workbook bytes, so drop it and ask for a new file.
        if (saved != null && preferences.getString(KEY_FORMAT, null) != FORMAT_XLSX) {
            releasePermission(saved)
            preferences.edit()
                .remove(KEY_URI)
                .remove(KEY_LAST_SAVED)
                .putBoolean(KEY_PROMPTED, false)
                .apply()
        }
        val current = savedUri()
        if (current != null && !hasWritePermission(current)) {
            preferences.edit().remove(KEY_URI).apply()
        }
        _state.value = DriveBackupState(
            linked = savedUri() != null,
            lastSavedAtMillis = preferences.getLong(KEY_LAST_SAVED, 0L).takeIf { it > 0 }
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
                lastError = "Android did not grant permanent access to that file."
            )
            return false
        }
        preferences.edit()
            .putString(KEY_URI, uri.toString())
            .putString(KEY_FORMAT, FORMAT_XLSX)
            .apply()
        _state.value = DriveBackupState(linked = true)
        return true
    }

    fun linkAndWrite(uri: Uri): Boolean {
        if (!link(uri)) return false
        scope.launch { writeNowInternal() }
        return true
    }

    /**
     * Copies the current workbook to [newUri] (possibly another Drive account),
     * switches the link, then deletes the old document. The delete is best effort:
     * the copy still succeeds if the provider refuses.
     */
    suspend fun moveTo(newUri: Uri): Boolean = withContext(Dispatchers.IO) {
        val old = savedUri()
        if (!link(newUri)) return@withContext false
        val written = writeNowInternal()
        if (written && old != null && old != newUri) {
            if (!deleteDocument(old)) {
                _state.value = _state.value.copy(
                    lastError = "Copied to the new location, but the old file could not be deleted."
                )
            }
        }
        written
    }

    fun unlink() {
        pendingWrite?.cancel()
        savedUri()?.let(::releasePermission)
        preferences.edit().remove(KEY_URI).apply()
        _state.value = DriveBackupState()
    }

    fun scheduleWrite(delayMillis: Long = 5_000) {
        if (writesHeld || savedUri() == null) return
        pendingWrite?.cancel()
        pendingWrite = scope.launch {
            delay(delayMillis)
            writeNowInternal()
        }
    }

    suspend fun writeNow(): Boolean = withContext(Dispatchers.IO) { writeNowInternal() }

    /**
     * Runs [restore] with auto-mirror writes paused, then links [uri] without writing,
     * so an existing backup being restored from is never overwritten with the local rows
     * it replaced (BKP-04, D137). Returns false when [restore] declines or link
     * permission is refused.
     */
    suspend fun restoreAndLink(uri: Uri, restore: suspend () -> Boolean): Boolean {
        pendingWrite?.cancel()
        pendingWrite = null
        writesHeld = true
        return try {
            writeMutex.withLock {
                val restored = runCatching { restore() }.getOrDefault(false)
                restored && link(uri)
            }
        } finally {
            writesHeld = false
            pendingWrite?.cancel()
            pendingWrite = null
        }
    }

    private suspend fun writeNowInternal(): Boolean {
        if (writesHeld) return false
        return writeMutex.withLock {
            if (writesHeld) return@withLock false
            writeLocked()
        }
    }

    private suspend fun writeLocked(): Boolean {
        val uri = savedUri() ?: return false
        return runCatching {
            val rows = snapshotProvider().filterNot { it.deleted }
            val bytes = XlsxWriter.write(rows, includeTotal = false, accountLabel = accountLabel)
            val stream = runCatching {
                appContext.contentResolver.openOutputStream(uri, "wt")
            }.getOrNull() ?: appContext.contentResolver.openOutputStream(uri, "w")
            stream?.use { output ->
                output.write(bytes)
                output.flush()
            } ?: error("No output stream for $uri")

            preferences.edit()
                .putLong(KEY_LAST_SAVED, System.currentTimeMillis())
                .remove(KEY_LAST_ERROR)
                .apply()
            _state.value = _state.value.copy(
                linked = true,
                lastSavedAtMillis = System.currentTimeMillis(),
                lastError = null
            )
            true
        }.getOrElse { failure ->
            preferences.edit()
                .putString(KEY_LAST_ERROR, failure.message.orEmpty())
                .apply()
            _state.value = _state.value.copy(
                linked = true,
                lastError = "Last backup failed. Will retry on the next change."
            )
            false
        }
    }

    private fun savedUri(): Uri? = preferences.getString(KEY_URI, null)?.let(Uri::parse)

    private fun hasWritePermission(uri: Uri): Boolean = appContext.contentResolver.persistedUriPermissions.any {
        it.uri == uri && it.isWritePermission
    }

    private fun takeWritePermission(uri: Uri): Boolean {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        return hasWritePermission(uri)
    }

    private fun releasePermission(uri: Uri) {
        runCatching {
            appContext.contentResolver.releasePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
    }

    private fun deleteDocument(uri: Uri): Boolean {
        val deleted = runCatching {
            DocumentsContract.deleteDocument(appContext.contentResolver, uri)
        }.isSuccess
        releasePermission(uri)
        return deleted
    }

    private companion object {
        const val KEY_URI = "linked_uri"
        const val KEY_LAST_SAVED = "last_saved"
        const val KEY_LAST_ERROR = "last_error"
        const val KEY_PROMPTED = "prompted"
        const val KEY_FORMAT = "backup_format"
        const val FORMAT_XLSX = "xlsx"
    }
}
