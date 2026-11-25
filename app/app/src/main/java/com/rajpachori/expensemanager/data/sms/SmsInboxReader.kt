package com.rajpachori.expensemanager.data.sms

import android.content.Context
import android.provider.Telephony
import android.net.Uri
import com.rajpachori.expensemanager.model.AppZone
import java.time.Instant
import java.time.LocalDate

/**
 * Reads the device inbox through `READ_SMS`, since the Android SMS Retriever APIs are
 * for OTP verification and cannot read transaction history.
 *
 * Messages older than the import window (D09) and senders outside the supported set
 * never leave this function, so unrelated personal messages are not retained
 * (SMS-04). This is a read-only query; nothing is written to the SMS store.
 */
object SmsInboxReader {

    const val WindowMonths = 12

    fun readRecent(context: Context): List<SmsMessage> {
        val since = LocalDate.now(AppZone)
            .minusMonths(WindowMonths.toLong())
            .atStartOfDay(AppZone)
            .toInstant()
        return readSince(context, since)
    }

    fun readSince(context: Context, since: Instant): List<SmsMessage> {
        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
        )
        val selection = "${Telephony.Sms.DATE} >= ?"
        val arguments = arrayOf(since.toEpochMilli().toString())

        val messages = mutableListOf<SmsMessage>()
        context.contentResolver.query(
            Uri.parse("content://sms/inbox"),
            projection,
            selection,
            arguments,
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
