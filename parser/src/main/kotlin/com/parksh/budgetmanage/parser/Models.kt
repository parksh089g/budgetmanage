package com.parksh.budgetmanage.parser

/** 알림 한 건의 원문. 안드로이드 의존성 없이 테스트할 수 있도록 순수 데이터로 둔다. */
data class RawNotification(
    val packageName: String,
    val title: String,
    val text: String,
    val postedAt: Long,
) {
    val fullText: String
        get() = listOf(title, text).filter { it.isNotBlank() }.joinToString("\n")
}

enum class PaymentType {
    /** 카드·페이 결제 */
    APPROVAL,
    /** 결제 취소·환불 */
    CANCEL,
    /** 결제가 아닌 계좌 출금 (보험, 적금, 페이 충전, 이체 등). 지출 합계와 따로 센다. */
    WITHDRAWAL,
    /** 계좌 입금 (급여 등). 사용자가 켰을 때만 수입으로 기록한다. */
    DEPOSIT,
}

/** 알림에서 뽑아낸 결제 정보. */
data class ParsedPayment(
    val amount: Long,
    val type: PaymentType,
    val merchant: String?,
    val cardName: String?,
    val occurredAt: Long,
    val sourcePackage: String,
    val sourceName: String,
    /** 카드사/은행/문자처럼 가맹점명이 정확한 출처인지 여부. 중복 합치기에서 우선한다. */
    val isFromCardIssuer: Boolean,
    /** 분류에 참고할 알림 원문 */
    val rawText: String = "",
    /** ISO 통화 코드. amount 는 이 통화의 최소 단위(원, 센트). */
    val currency: String = Money.KRW,
    /** [CardTypes.CHECK] / [CardTypes.CREDIT], 알림에서 알 수 없으면 null */
    val cardType: String? = null,
)

object CardTypes {
    const val CHECK = "CHECK"
    const val CREDIT = "CREDIT"
}
