package com.rajpachori.expensemanager.data.sms

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant

class SmsScanWindowTest {

    private val policy = Instant.parse("2024-01-01T00:00:00Z")
    private val overlap = Duration.ofMinutes(5)

    @Test
    fun `first scan starts at the policy start`() {
        assertEquals(
            policy,
            SmsScanWindow.start(policy, cutoff = null, lastScanned = null, overlap = overlap),
        )
    }

    @Test
    fun `a later cutoff wins over the policy start`() {
        val cutoff = Instant.parse("2025-04-01T00:00:00Z")

        assertEquals(
            cutoff,
            SmsScanWindow.start(policy, cutoff, lastScanned = null, overlap = overlap),
        )
    }

    @Test
    fun `a later watermark wins and keeps the overlap`() {
        val lastScanned = Instant.parse("2026-11-19T14:30:00Z")

        assertEquals(
            Instant.parse("2026-11-19T14:25:00Z"),
            SmsScanWindow.start(policy, cutoff = null, lastScanned, overlap = overlap),
        )
    }

    @Test
    fun `the cutoff still protects replaced months after a scan`() {
        val cutoff = Instant.parse("2025-04-01T00:00:00Z")
        val lastScanned = Instant.parse("2025-03-20T10:00:00Z")

        assertEquals(cutoff, SmsScanWindow.start(policy, cutoff, lastScanned, overlap))
    }

    @Test
    fun `the scan bound is never earlier than its start`() {
        val now = Instant.parse("2026-11-20T11:00:00Z")
        val later = now.plusSeconds(60)

        assertEquals(now, SmsScanWindow.end(now, start = now.minusSeconds(60)))
        assertEquals(later, SmsScanWindow.end(now, start = later))
    }
}
