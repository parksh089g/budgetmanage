package com.parksh.budgetmanage.parser

import kotlin.math.abs

/**
 * 삼성페이와 카드사가 같은 결제를 각각 알려 주는 경우를 하나로 합친다.
 *
 * 기준: 금액과 승인/취소가 같고, 5분 안에, 서로 다른 앱에서 온 알림.
 * 같은 앱에서 같은 금액이 연달아 오면 실제로 두 번 결제한 것으로 본다
 * (같은 알림이 다시 올라오는 경우는 원문 비교로 따로 거른다).
 */
object Deduplicator {

    const val WINDOW_MS = 5 * 60 * 1000L

    fun isDuplicate(existing: ParsedPayment, incoming: ParsedPayment): Boolean {
        if (existing.amount != incoming.amount) return false
        if (existing.currency != incoming.currency) return false
        if (existing.type != incoming.type) return false
        if (abs(existing.occurredAt - incoming.occurredAt) > WINDOW_MS) return false
        return existing.sourcePackage != incoming.sourcePackage
    }

    /** 카드사·문자 쪽 가맹점명과 카드명을 우선해서 합친다. */
    fun merge(existing: ParsedPayment, incoming: ParsedPayment): ParsedPayment {
        val preferIncoming = incoming.isFromCardIssuer && !existing.isFromCardIssuer
        val (primary, secondary) = if (preferIncoming) incoming to existing else existing to incoming
        return existing.copy(
            merchant = primary.merchant ?: secondary.merchant,
            cardName = primary.cardName ?: secondary.cardName,
            cardType = primary.cardType ?: secondary.cardType,
            occurredAt = minOf(existing.occurredAt, incoming.occurredAt),
            isFromCardIssuer = existing.isFromCardIssuer || incoming.isFromCardIssuer,
        )
    }
}
