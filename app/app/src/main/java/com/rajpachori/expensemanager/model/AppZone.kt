package com.rajpachori.expensemanager.model

import java.time.ZoneId

/**
 * India-only product (D12): grouping and display use IST regardless of where the
 * device currently is. A transaction at 11:02 PM on 30 Jun belongs to June even if
 * the phone is in London.
 */
val AppZone: ZoneId = ZoneId.of("Asia/Kolkata")
