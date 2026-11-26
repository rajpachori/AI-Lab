package com.rajpachori.expensemanager.data.sms

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.data.Fixtures
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.SourceSms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.LocalDateTime

class SmsRepairTest {

    private val original = Fixtures.transactions.first { it.id == "j26_kims" }

    private fun unknownMerchant(edited: Boolean = false) = original.copy(
        merchant = SmsParser.UnknownMerchant,
        category = Categories.Uncategorized,
        userEdited = edited,
        sourceSms = SourceSms(
            sender = "AX-HDFCBK-S",
            receivedAt = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(AppZone).toInstant(),
            body = "HDFC Bank: Rs.500.00 debited from A/c XX1234 on 01-09-26 " +
                "towards Swiggy. Ref 111222333444.",
        ),
    )

    @Test
    fun `unknown merchant is repaired from the original sms`() {
        val repaired = SmsRepair.repairUnknownMerchants(listOf(unknownMerchant())).single()

        assertEquals("Swiggy", repaired.merchant)
        assertEquals("cat_food", repaired.category.id)
        assertEquals(original.amountMinor, repaired.amountMinor)
        assertEquals(original.occurredAt, repaired.occurredAt)
    }

    @Test
    fun `user edited rows are left alone`() {
        val edited = unknownMerchant(edited = true)

        val repaired = SmsRepair.repairUnknownMerchants(listOf(edited)).single()

        assertSame(edited, repaired)
    }

    @Test
    fun `known merchants are untouched`() {
        val repaired = SmsRepair.repairUnknownMerchants(listOf(original)).single()

        assertSame(original, repaired)
    }
}
