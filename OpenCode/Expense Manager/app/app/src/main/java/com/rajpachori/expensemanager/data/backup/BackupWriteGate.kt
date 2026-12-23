package com.rajpachori.expensemanager.data.backup

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Pure write-hold/serialization gate for the linked Google Drive backup mirror
 * (BKP-04, D137). While a restore holds writes, scheduled writes are dropped without
 * waiting for the mutex and direct writes return false; an in-flight write finishes
 * before a restore acquires the mutex, and no new write starts until the restore and
 * its link step finish.
 */
class BackupWriteGate {

    private val mutex = Mutex()

    @Volatile
    private var held = false

    /** False while writes are held so scheduled writes can drop without locking. */
    fun allowsScheduledWrite(): Boolean = !held

    /**
     * Runs [write] under the mutex unless writes are held. The first held check avoids
     * waiting on a restore that holds the lock; the inner check closes the race where
     * a restore starts while this write is waiting for the mutex.
     */
    suspend fun write(write: suspend () -> Boolean): Boolean {
        if (held) return false
        return mutex.withLock {
            if (held) return@withLock false
            write()
        }
    }

    /**
     * Calls [onHold], then holds writes across the serialized [restore] and [link].
     * [link] runs only when [restore] returns true; a restore failure (including a
     * thrown exception) returns false. In all cases the hold is released and
     * [onRelease] runs in `finally`.
     */
    suspend fun restoreAndLink(
        onHold: () -> Unit,
        restore: suspend () -> Boolean,
        link: suspend () -> Boolean,
        onRelease: () -> Unit
    ): Boolean {
        onHold()
        held = true
        return try {
            mutex.withLock {
                val restored = runCatching { restore() }.getOrDefault(false)
                restored && link()
            }
        } finally {
            held = false
            onRelease()
        }
    }
}
