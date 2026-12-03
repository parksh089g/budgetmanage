package com.parksh.budgetmanage.parser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeduplicatorTest {

    private fun payment(pkg: String, merchant: String?, card: String?, at: Long, issuer: Boolean, amount: Long = 12340) =
        ParsedPayment(amount, PaymentType.APPROVAL, merchant, card, at, pkg, pkg, issuer)

    private val spay = payment("com.samsung.android.spay", "STARBUCKS", null, 1_000_000, issuer = false)
    private val card = payment("com.kjbank.smart", "스타벅스광주상무점", "광주카드(1*2*)", 1_060_000, issuer = true)

    @Test
    fun `삼성페이와 카드사 알림은 하나로 합친다`() {
        assertTrue(Deduplicator.isDuplicate(spay, card))
        val merged = Deduplicator.merge(spay, card)
        assertEquals("스타벅스광주상무점", merged.merchant)
        assertEquals("광주카드(1*2*)", merged.cardName)
        assertEquals(1_000_000, merged.occurredAt)
    }

    @Test
    fun `금액이 다르거나 시간이 멀면 다른 결제`() {
        assertFalse(Deduplicator.isDuplicate(spay, card.copy(amount = 12000)))
        assertFalse(Deduplicator.isDuplicate(spay, card.copy(occurredAt = 1_000_000 + Deduplicator.WINDOW_MS + 1)))
        assertFalse(Deduplicator.isDuplicate(spay, card.copy(type = PaymentType.CANCEL)))
    }

    @Test
    fun `같은 앱에서 같은 금액이 두 번이면 두 번 결제한 것`() {
        assertFalse(Deduplicator.isDuplicate(card, card.copy(occurredAt = card.occurredAt + 30_000)))
    }
}
