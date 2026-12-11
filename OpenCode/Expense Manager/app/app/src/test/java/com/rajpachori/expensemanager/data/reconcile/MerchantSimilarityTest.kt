package com.rajpachori.expensemanager.data.reconcile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The merchant comparison (D95).
 *
 * An SBI card SMS squashes the payee into one word - `Hallisanthevegetables` - while the
 * statement prints `HALLI SANTHE VEGETABLE IN`. Word overlap therefore found nothing at all,
 * on every row, and the merchant stopped being evidence. The names below are taken verbatim
 * from a real statement and its SMS so the measure is pinned to what actually arrives.
 */
class MerchantSimilarityTest {

    private fun score(description: String, merchant: String) =
        MerchantSimilarity.similarity(description, merchant)

    @Test
    fun `a squashed sms merchant still resembles the printed description`() {
        // `IN` is a noise suffix on the statement, so the printed side is one letter longer
        // than the SMS; a near-perfect overlap is the point, not an exact 1.0.
        assertTrue(score("HALLI SANTHE VEGETABLE IN", "Hallisanthevegetables") >= 0.9)
        assertEquals(1.0, score("NNR SUPER MARKET IN", "Nnrsupermarket"), 0.001)
        assertEquals(1.0, score("TRENT LIMITED IN", "Trentlimited"), 0.001)
        assertEquals(1.0, score("UPI-JIO Postpaid", "JIOPostpaid"), 0.001)
    }

    @Test
    fun `a truncated sms merchant still clears the strong threshold`() {
        // The statement prints the payee, the SMS keeps a prefix of it.
        assertTrue(score("M S BRIGHT CHILDRENS C IN", "Msbrightchildrenscl") >= 0.4)
        assertTrue(score("UPI-BIGTREE ENTERTAINMERIVATE LIMITED", "Bigtreeentertainmentp") >= 0.4)
        assertTrue(score("UPI-Agoda Company Pte L", "AgodaCompanyPteLtd") >= 0.4)
        assertTrue(score("SHAFIQ AHAMED KHAN IN", "Shafiqahamedkhan") >= 0.4)
    }

    @Test
    fun `whole word overlap still works on its own`() {
        // The savings and ICICI layouts keep their spaces, so the original rule must not have
        // been weakened by adding the second one.
        assertEquals(1.0, score("UPI-DOMINOS PIZZA", "DominosPizza"), 0.001)
        assertEquals(1.0, score("IMPS RAJDARSHANPACHORI", "RAJ DARSHAN PACHORI"), 0.001)
    }

    @Test
    fun `unrelated payees do not resemble each other`() {
        assertTrue(score("NNR SUPER MARKET IN", "Croma") < 0.3)
        assertTrue(score("SRI VEER TEJA MEDICAL IN", "Croma") < 0.3)
        assertTrue(score("ISIRI HOSPITALITY PRIV IN", "Croma") < 0.3)
    }

    @Test
    fun `scattered letters are not a payee`() {
        // Taken from a real run: this pair cleared the threshold while the measure allowed
        // letters in any order, and reported a six-day-old purchase at a different shop as a
        // possible match. A contiguous run is what a name shares with its own SMS.
        assertTrue(score("UPI-Avighna Enterprises", "Decathlon Sports") < 0.3)
        assertTrue(score("SAI KRISHNA SERVICE ST IN", "Decathlon Sports") < 0.3)
    }

    @Test
    fun `one shared short word is not enough`() {
        // Both are six letters or fewer once squashed, or share only noise.
        assertTrue(score("UPI-PAYMENT TO CARD", "Netflix") < 0.6)
        assertTrue(score("CROMA", "Croma") > 0.9) // exact, short, still recognisable
    }

    @Test
    fun `a short fragment cannot line up with a long description`() {
        // Below six letters the squashed comparison is switched off, so a tiny merchant
        // cannot score 1.0 by being a subsequence of something long.
        assertEquals(0.0, MerchantSimilarity.squashedSimilarity("Croma", "Croma Store Bengaluru"), 0.001)
        assertEquals(0.0, MerchantSimilarity.squashedSimilarity("PVR", "PVR INOX LIMITED"), 0.001)
    }

    @Test
    fun `noise words alone score nothing`() {
        assertEquals(0.0, score("UPI PAYMENT TO CARD IN", ""), 0.001)
        assertEquals(0.0, score("", "Nnrsupermarket"), 0.001)
    }

    @Test
    fun `similarity never exceeds one`() {
        val names = listOf(
            "HALLI SANTHE VEGETABLE IN" to "Hallisanthevegetables",
            "NNR SUPER MARKET IN" to "Nnr super market in",
            "ZUDIO A UNIT OF TRENT IN" to "Zudioaunitoftrent",
        )
        names.forEach { (description, merchant) ->
            val value = score(description, merchant)
            assertTrue("$description vs $merchant gave $value", value <= 1.0)
            assertTrue("$description vs $merchant gave $value", value >= 0.0)
        }
    }
}
