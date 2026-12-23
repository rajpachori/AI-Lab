package com.rajpachori.expensemanager.data.backup

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * F09-B01 / LAB-125 / D137 - pure write-hold and serialization gate extracted from
 * DriveBackupManager (BKP-04).
 */
class BackupWriteGateTest {

    @Test
    fun `writes are allowed while free and blocked only while held`() = runTest {
        val gate = BackupWriteGate()

        assertTrue(gate.allowsScheduledWrite())
        gate.restoreAndLink(
            onHold = {},
            restore = {
                assertFalse(gate.allowsScheduledWrite())
                true
            },
            link = {
                assertFalse(gate.allowsScheduledWrite())
                true
            },
            onRelease = {}
        )
        assertTrue(gate.allowsScheduledWrite())
    }

    @Test
    fun `write runs the block when free and returns its result`() = runTest {
        val gate = BackupWriteGate()
        var calls = 0

        assertTrue(
            gate.write {
                calls++
                true
            }
        )
        assertFalse(
            gate.write {
                calls++
                false
            }
        )

        assertEquals(2, calls)
        assertTrue(gate.allowsScheduledWrite())
    }

    @Test
    fun `write returns false without running the block while writes are held`() = runTest {
        val gate = BackupWriteGate()
        val restoreStarted = CompletableDeferred<Unit>()
        val releaseRestore = CompletableDeferred<Unit>()
        var blockRan = false
        val restoreJob = launch(start = CoroutineStart.UNDISPATCHED) {
            gate.restoreAndLink(
                onHold = {},
                restore = {
                    restoreStarted.complete(Unit)
                    releaseRestore.await()
                    true
                },
                link = { true },
                onRelease = {}
            )
        }

        restoreStarted.await()
        assertFalse(gate.allowsScheduledWrite())
        assertFalse(
            gate.write {
                blockRan = true
                true
            }
        )
        assertFalse(blockRan)

        releaseRestore.complete(Unit)
        restoreJob.join()
        assertTrue(gate.allowsScheduledWrite())
        assertTrue(
            gate.write {
                blockRan = true
                true
            }
        )
        assertTrue(blockRan)
    }

    @Test
    fun `a writer waiting on the lock rechecks held and does not run after restore takes hold`() = runTest {
        val gate = BackupWriteGate()
        val firstEntered = CompletableDeferred<Unit>()
        val releaseFirst = CompletableDeferred<Unit>()
        val events = mutableListOf<String>()
        var secondRan = false
        var secondResult: Boolean? = null
        var restoreResult: Boolean? = null

        val first = launch(start = CoroutineStart.UNDISPATCHED) {
            val ok = gate.write {
                events += "first-write"
                firstEntered.complete(Unit)
                releaseFirst.await()
                true
            }
            events += "first-done:$ok"
        }
        firstEntered.await()

        val second = launch(start = CoroutineStart.UNDISPATCHED) {
            secondResult = gate.write {
                secondRan = true
                true
            }
        }

        val restore = launch(start = CoroutineStart.UNDISPATCHED) {
            restoreResult = gate.restoreAndLink(
                onHold = { events += "onHold" },
                restore = {
                    events += "restore"
                    true
                },
                link = {
                    events += "link"
                    true
                },
                onRelease = { events += "onRelease" }
            )
        }
        assertFalse(gate.allowsScheduledWrite())

        releaseFirst.complete(Unit)
        first.join()
        second.join()
        restore.join()

        assertFalse(secondRan)
        assertEquals(false, secondResult)
        assertEquals(true, restoreResult)
        assertEquals(
            listOf("first-write", "onHold", "first-done:true", "restore", "link", "onRelease"),
            events
        )
        assertTrue(gate.allowsScheduledWrite())
    }

    @Test
    fun `restoreAndLink calls hold restore link and release in order`() = runTest {
        val gate = BackupWriteGate()
        val events = mutableListOf<String>()

        val result = gate.restoreAndLink(
            onHold = { events += "onHold" },
            restore = {
                events += "restore"
                true
            },
            link = {
                events += "link"
                true
            },
            onRelease = { events += "onRelease" }
        )

        assertTrue(result)
        assertEquals(listOf("onHold", "restore", "link", "onRelease"), events)
        assertTrue(gate.allowsScheduledWrite())
    }

    @Test
    fun `restoreAndLink returns the link result and calls link after restore`() = runTest {
        val gate = BackupWriteGate()
        var linkCalls = 0

        assertFalse(
            gate.restoreAndLink(
                onHold = {},
                restore = { true },
                link = {
                    linkCalls++
                    false
                },
                onRelease = {}
            )
        )
        assertTrue(
            gate.restoreAndLink(
                onHold = {},
                restore = { true },
                link = {
                    linkCalls++
                    true
                },
                onRelease = {}
            )
        )

        assertEquals(2, linkCalls)
        assertTrue(gate.allowsScheduledWrite())
    }

    @Test
    fun `restoreAndLink skips link and returns false when restore declines`() = runTest {
        val gate = BackupWriteGate()
        val events = mutableListOf<String>()

        val result = gate.restoreAndLink(
            onHold = { events += "onHold" },
            restore = {
                events += "restore"
                false
            },
            link = {
                events += "link"
                true
            },
            onRelease = { events += "onRelease" }
        )

        assertFalse(result)
        assertEquals(listOf("onHold", "restore", "onRelease"), events)
        assertTrue(gate.allowsScheduledWrite())
    }

    @Test
    fun `restoreAndLink handles a thrown restore and still releases the hold`() = runTest {
        val gate = BackupWriteGate()
        val events = mutableListOf<String>()

        val result = gate.restoreAndLink(
            onHold = { events += "onHold" },
            restore = {
                events += "restore"
                error("restore failed")
            },
            link = {
                events += "link"
                true
            },
            onRelease = { events += "onRelease" }
        )

        assertFalse(result)
        assertEquals(listOf("onHold", "restore", "onRelease"), events)
        assertTrue(gate.allowsScheduledWrite())
    }

    @Test
    fun `restoreAndLink propagates a link failure and still releases the hold`() = runTest {
        val gate = BackupWriteGate()
        val events = mutableListOf<String>()
        var thrown: Throwable? = null

        try {
            gate.restoreAndLink(
                onHold = { events += "onHold" },
                restore = {
                    events += "restore"
                    true
                },
                link = {
                    events += "link"
                    throw IllegalStateException("link failed")
                },
                onRelease = {
                    events += "onRelease"
                    assertTrue(gate.allowsScheduledWrite())
                }
            )
        } catch (failure: IllegalStateException) {
            thrown = failure
        }

        assertNotNull(thrown)
        assertEquals(listOf("onHold", "restore", "link", "onRelease"), events)
        assertTrue(gate.allowsScheduledWrite())
    }
}
