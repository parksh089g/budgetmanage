package com.parksh.budgetmanage.parser

import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 실제 알림 샘플을 받기 전까지는 흔한 형식을 가정한 예시로 테스트한다.
 * 사용자가 보내 준 실제 문구는 여기에 케이스로 추가한다.
 */
class PaymentParserTest {

    private val posted = ZonedDateTime.of(2026, 12, 3, 19, 31, 10, 0, PaymentParser.ZONE).toInstant().toEpochMilli()

    private fun raw(pkg: String, title: String, text: String) = RawNotification(pkg, title, text, posted)

    @Test
    fun `광주은행 카드 승인 문자 형식`() {
        val p = PaymentParser.parse(
            raw(
                "com.samsung.android.messaging", "15881771",
                "[Web발신]\n광주카드(1*2*)승인\n홍*동\n12,340원 일시불\n12/03 19:30\n스타벅스광주상무점\n누적123,450원",
            )
        )
        assertNotNull(p)
        assertEquals(12340, p.amount)
        assertEquals(PaymentType.APPROVAL, p.type)
        assertEquals("스타벅스광주상무점", p.merchant)
        assertEquals("광주카드(1*2*)", p.cardName)
        val expected = ZonedDateTime.of(2026, 12, 3, 19, 30, 0, 0, PaymentParser.ZONE).toInstant().toEpochMilli()
        assertEquals(expected, p.occurredAt)
        assertTrue(p.isFromCardIssuer)
    }

    @Test
    fun `한 줄 카드 승인 형식`() {
        val p = PaymentParser.parse(
            raw("com.kjbank.smart", "광주은행", "[광주은행] 체크카드 승인 박*후님 8,500원 12/03 12:10 김밥천국 잔액 312,000원")
        )
        assertNotNull(p)
        assertEquals(8500, p.amount)
        assertEquals("김밥천국", p.merchant)
        assertEquals("광주은행 체크카드", p.cardName)
        assertEquals("광주은행", p.sourceName)
    }

    @Test
    fun `승인 취소`() {
        val p = PaymentParser.parse(
            raw("com.kjbank.smart", "광주은행", "[광주은행] 체크카드 승인취소 8,500원 12/03 12:20 김밥천국")
        )
        assertNotNull(p)
        assertEquals(PaymentType.CANCEL, p.type)
        assertEquals(8500, p.amount)
        assertEquals("김밥천국", p.merchant)
    }

    @Test
    fun `삼성페이 푸시 - 가맹점 에서`() {
        val p = PaymentParser.parse(
            raw("com.samsung.android.spay", "삼성 월렛", "GS25 광주점에서 3,200원 결제되었습니다.")
        )
        assertNotNull(p)
        assertEquals(3200, p.amount)
        assertEquals("GS25 광주점", p.merchant)
        assertEquals("삼성월렛", p.sourceName)
        assertTrue(!p.isFromCardIssuer)
    }

    @Test
    fun `삼성페이 푸시 - 원화 기호`() {
        val p = PaymentParser.parse(raw("com.samsung.android.spay", "결제 완료", "₩15,000\n이디야커피 첨단점"))
        assertNotNull(p)
        assertEquals(15000, p.amount)
        assertEquals("이디야커피 첨단점", p.merchant)
    }

    @Test
    fun `카카오페이 가맹점 라벨`() {
        val p = PaymentParser.parse(
            raw("com.kakaopay.app", "카카오페이", "결제 완료\n가맹점: 쿠팡이츠\n결제금액 23,900원")
        )
        assertNotNull(p)
        assertEquals(23900, p.amount)
        assertEquals("쿠팡이츠", p.merchant)
    }

    @Test
    fun `누적 금액과 잔액은 결제 금액이 아니다`() {
        assertEquals(4500, PaymentParser.findAmount("누적 100,000원 승인 4,500원"))
        assertEquals(4500, PaymentParser.findAmount("잔액 52,000원 결제 4,500원"))
    }

    @Test
    fun `결제가 아닌 알림은 무시`() {
        assertNull(PaymentParser.parse(raw("com.kjbank.smart", "광주은행", "12월 카드 결제예정금액 512,300원")))
        assertNull(PaymentParser.parse(raw("com.kakaopay.app", "카카오페이", "(광고) 5,000원 할인 쿠폰 도착")))
        assertNull(PaymentParser.parse(raw("com.samsung.android.spay", "삼성 월렛", "결제가 실패했습니다 3,000원")))
        assertNull(PaymentParser.parse(raw("com.kakao.talk", "친구", "오늘 날씨 좋다")))
    }

    @Test
    fun `카카오톡은 카카오페이 알림만 신뢰`() {
        assertTrue(SourceApps.isTrusted(raw("com.kakao.talk", "카카오페이", "결제 완료 12,000원")))
        assertTrue(!SourceApps.isTrusted(raw("com.kakao.talk", "친구", "나 커피 5,000원 결제함")))
        assertTrue(!SourceApps.isTrusted(raw("com.some.shop", "쇼핑", "결제 완료 5,000원")))
    }

    @Test
    fun `입금은 DEPOSIT 으로 구분`() {
        val p = PaymentParser.parse(raw("com.kbstar.kbbank", "입금 2,500,000원", "박*후님 12/03 09:00 949002-**-***578\n(주)회사 급여입금 2,500,000 잔액3,109,652"))
        assertNotNull(p)
        assertEquals(PaymentType.DEPOSIT, p.type)
        assertEquals(2_500_000, p.amount)
        assertEquals("급여", CategoryClassifier.classifyIncome(p.merchant, p.rawText))
        assertNull(PaymentParser.parse(raw("com.kbstar.kbbank", "알림", "입금 예정 금액 10,000원")))
    }

    @Test
    fun `체크 신용 구분`() {
        assertEquals(CardTypes.CHECK, PaymentParser.parse(raw("com.kjbank.smart", "광주은행", "[광주은행] 체크카드 승인 8,500원 12/03 12:10 김밥천국"))?.cardType)
        assertEquals(CardTypes.CREDIT, PaymentParser.parse(raw("com.shcard.smartpay", "신한카드", "신한카드(1234) 신용 승인 12,000원 12/03 12:10 GS25"))?.cardType)
        assertNull(PaymentParser.parse(raw("com.samsung.android.messaging", "1588", "[Web발신]\n광주카드(1*2*)승인\n12,340원 일시불\n12/03 19:30\n스타벅스"))?.cardType)
    }
}
