package com.parksh.budgetmanage.parser

import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** 사용자가 보내 준 실제 알림 문구 (2026-12-03 캡처). */
class RealSamplesTest {

    private val posted = ZonedDateTime.of(2026, 12, 3, 18, 8, 0, 0, PaymentParser.ZONE).toInstant().toEpochMilli()

    @Test
    fun `광주 와뱅크 잔액변동 - 회차 출금은 결제가 아닌 정기출금`() {
        val raw = RawNotification(
            "com.kjbank.asb.pbanking", "잔액변동알림",
            "(출금) 100,000원 12월분 004회차 12/03 18:07\n▶ 계좌번호 : 1121-025-***221\n▶ 잔액 : 1,569,469원",
            posted,
        )
        val p = PaymentParser.parse(raw)
        assertNotNull(p)
        assertEquals(PaymentType.WITHDRAWAL, p.type)
        assertEquals(100_000, p.amount)
        assertEquals("정기출금 12월분 004회차", p.merchant)
        assertEquals("광주은행 계좌", p.cardName)
        assertEquals("정기출금", CategoryClassifier.classifyWithdrawal(p.merchant, raw.fullText))
        val expected = ZonedDateTime.of(2026, 12, 3, 18, 7, 0, 0, PaymentParser.ZONE).toInstant().toEpochMilli()
        assertEquals(expected, p.occurredAt)
    }

    @Test
    fun `카카오페이 자동결제`() {
        val raw = RawNotification(
            "com.kakaopay.app", "결제가 완료되었어요",
            "주식회사 우아한형제들에서 1,990원이 자동결제되었어요.",
            posted,
        )
        val p = PaymentParser.parse(raw)
        assertNotNull(p)
        assertEquals(PaymentType.APPROVAL, p.type)
        assertEquals(1_990, p.amount)
        assertEquals("우아한형제들", p.merchant)
        assertEquals("배달", CategoryClassifier.classify(p.merchant))
    }

    @Test
    fun `KB스타뱅킹 카카오페이 충전 출금`() {
        val raw = RawNotification(
            "com.kbstar.kbbank", "출금 10,000원",
            "박*후님 12/03 09:40 949002-**-***578\n카카오페이 FBS출금 10,000 잔액109,652",
            posted,
        )
        val p = PaymentParser.parse(raw)
        assertNotNull(p)
        assertEquals(PaymentType.WITHDRAWAL, p.type)
        assertEquals(10_000, p.amount)
        assertEquals("카카오페이", p.merchant)
        assertEquals("페이충전", CategoryClassifier.classifyWithdrawal(p.merchant, raw.fullText))
    }

    @Test
    fun `보험 출금`() {
        assertEquals("보험", CategoryClassifier.classifyWithdrawal("삼성생명", ""))
        assertEquals("저축", CategoryClassifier.classifyWithdrawal("정기적금", ""))
    }
}
