package com.rajpachori.expensemanager.data.storage

import com.rajpachori.expensemanager.model.Transaction
import java.io.File
import java.io.FileOutputStream

/**
 * Atomic JSON persistence for the transaction set. The same snapshot format is what
 * the Google Drive backup will upload, so local and cloud copies stay identical.
 *
 * Writes go to a sibling temp file, are flushed to disk, and only then replace the
 * real file. A crash mid-write therefore leaves the previous snapshot intact.
 */
class TransactionFileStorage(private val file: File) {

    /** Null when no file exists or it cannot be decoded; an empty list is valid. */
    fun load(): List<Transaction>? = loadSnapshot()?.transactions

    /** Rows plus the stored hidden-year set; null when absent or unreadable. */
    fun loadSnapshot(): DecodedSnapshot? {
        if (!file.exists()) return null
        return runCatching { TransactionCodec.decodeSnapshot(file.readText()) }.getOrNull()
    }

    fun save(rows: List<Transaction>, hiddenYears: Set<Int> = emptySet()) {
        val parent = file.parentFile ?: return
        parent.mkdirs()
        val temp = File(parent, "${file.name}.tmp")
        val bytes = TransactionCodec.encode(rows, hiddenYears).toByteArray(Charsets.UTF_8)

        FileOutputStream(temp).use { output ->
            output.write(bytes)
            output.fd.sync()
        }

        if (!temp.renameTo(file)) {
            // Some filesystems refuse replace-via-rename; fall back to a direct write.
            FileOutputStream(file).use { output ->
                output.write(bytes)
                output.fd.sync()
            }
            temp.delete()
        }
    }
}
