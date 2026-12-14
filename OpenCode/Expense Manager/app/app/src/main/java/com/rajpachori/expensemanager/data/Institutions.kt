package com.rajpachori.expensemanager.data

import com.rajpachori.expensemanager.model.Institution

/** Institutions for the v1 SMS corpus (D08). Suffixes are masked digits only. */
object Institutions {
    val Icici = Institution("inst_icici", "ICICI", "870")
    val Hdfc = Institution("inst_hdfc", "HDFC", "112")
    val Sbi = Institution("inst_sbi", "SBI", "449")
    val Axis = Institution("inst_axis", "Axis", "203")
    val Kotak = Institution("inst_kotak", "Kotak", "771")
    val AmazonPay = Institution("inst_amazonpay", "Amazon Pay", null)
    val PhonePe = Institution("inst_phonepe", "PhonePe", null)
    val GPay = Institution("inst_gpay", "Google Pay", null)

    val all: List<Institution> = listOf(
        Icici,
        Hdfc,
        Sbi,
        Axis,
        Kotak,
        AmazonPay,
        PhonePe,
        GPay
    )
}
