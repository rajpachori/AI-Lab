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

    fun readInbox(
        context: Context,
        from: Instant = SmsImportPolicy.StartInstant,
    ): List<SmsMessage> {
        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
        )

        val messages = mutableListOf<SmsMessage>()
        context.contentResolver.query(
            Uri.parse("content://sms/inbox"),
            projection,
            "${Telephony.Sms.DATE} >= ?",
            arrayOf(from.toEpochMilli().toString()),
            "${Telephony.Sms.DATE} DESC",
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
            val addressColumn = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val bodyColumn = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateColumn = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)

            while (cursor.moveToNext()) {
                val address = cursor.getString(addressColumn) ?: continue
                val body = cursor.getString(bodyColumn) ?: continue
                if (!SmsParser.isSupportedSender(address)) continue

                messages += SmsMessage(
                    id = "sms_" + cursor.getLong(idColumn),
                    sender = address,
                    body = body,
                    receivedAt = Instant.ofEpochMilli(cursor.getLong(dateColumn)),
                )
            }
        }
        return messages
    }
}
