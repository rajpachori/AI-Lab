package com.rajpachori.expensemanager.data.sms

import android.content.Context
import android.net.Uri
import android.provider.Telephony
import java.time.Instant

/**
 * Reads the device inbox through `READ_SMS`, since the Android SMS Retriever APIs are
 * for OTP verification and cannot read transaction history.
 *
 * The product decision is to import supported bank SMS from 1 January 2024 onwards
 * (D09), while leaving older orphaned provider rows untouched. Only sender IDs from
 * the eight supported institutions leave this function, so OTP, personal and
 * unrelated messages are never retained (SMS-04). This is a read-only query; nothing
 * is written to the SMS store.
 */
object SmsInboxReader {

    /** Null means the provider was unavailable (for example, permission was revoked). */
    fun readInbox(
        context: Context,
        from: Instant = SmsImportPolicy.StartInstant,
        until: Instant = Instant.now(),
    ): List<SmsMessage>? {
        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
        )

        val messages = mutableListOf<SmsMessage>()
        val cursor = context.contentResolver.query(
            Uri.parse("content://sms/inbox"),
            projection,
            "${Telephony.Sms.DATE} >= ? AND ${Telephony.Sms.DATE} <= ?",
            arrayOf(from.toEpochMilli().toString(), until.toEpochMilli().toString()),
            "${Telephony.Sms.DATE} DESC",
        ) ?: return null
        cursor.use {
            val idColumn = it.getColumnIndexOrThrow(Telephony.Sms._ID)
            val addressColumn = it.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val bodyColumn = it.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateColumn = it.getColumnIndexOrThrow(Telephony.Sms.DATE)

            while (it.moveToNext()) {
                val address = it.getString(addressColumn) ?: continue
                val body = it.getString(bodyColumn) ?: continue
                if (!SmsParser.isSupportedSender(address)) continue

                messages += SmsMessage(
                    id = "sms_" + it.getLong(idColumn),
                    sender = address,
                    body = body,
                    receivedAt = Instant.ofEpochMilli(it.getLong(dateColumn)),
                )
            }
        }
        return messages
    }
}
