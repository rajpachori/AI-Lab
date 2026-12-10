package com.rajpachori.expensemanager.data.storage

import com.rajpachori.expensemanager.data.reconcile.ReconcileDraft
import java.io.File
import java.io.FileOutputStream
import java.time.Duration
import java.time.Instant

/**
 * Atomic persistence for the last reconciliation run (D81).
 *
 * Same temp-then-rename dance as [TransactionFileStorage]: a crash mid-write must leave the
 * previous draft intact, otherwise trading one lost batch for a corrupt one is not a fix.
 *
 * A draft older than [maxAge] is discarded on read. A monthly reconciliation that was left
 * half-finished over a week is worth resuming; one from two months ago is not, and its
 * mismatches probably no longer match the transaction set.
 */
class ReconcileDraftFileStorage(
    private val file: File,
    private val maxAge: Duration = Duration.ofDays(30),
) {

    /** Null when there is no draft, it is unreadable, or it is too old to resume. */
    fun load(now: Instant = Instant.now()): ReconcileDraft? {
        if (!file.exists()) return null
        val text = runCatching { file.readText() }.getOrNull() ?: return null
        val savedAt = runCatching {
            Instant.ofEpochMilli(savedAtOf(text))
        }.getOrNull() ?: return null

        if (Duration.between(savedAt, now) > maxAge) {
            clear()
            return null
        }
        val draft = ReconcileDraftCodec.decode(text)
        if (draft == null) clear()
        return draft
    }

    fun save(draft: ReconcileDraft?) {
        if (draft == null || draft.isEmpty) {
            clear()
            return
        }
        val parent = file.parentFile ?: return
        parent.mkdirs()
        val temp = File(parent, "${file.name}.tmp")
        val bytes = ReconcileDraftCodec.encode(draft).toByteArray(Charsets.UTF_8)

        FileOutputStream(temp).use { output ->
            output.write(bytes)
            output.fd.sync()
        }

        if (!temp.renameTo(file)) {
            FileOutputStream(file).use { output ->
                output.write(bytes)
                output.fd.sync()
            }
            temp.delete()
        }
    }

    fun clear() {
        file.delete()
        File(file.parentFile, "${file.name}.tmp").delete()
    }

    /** Reads just the save time, so an unreadable body still cannot resurrect an old draft. */
    private fun savedAtOf(text: String): Long =
        Regex(""""savedAtEpochMillis"\s*:\s*(\d+)""").find(text)
            ?.groupValues
            ?.get(1)
            ?.toLong()
            ?: 0L
}
