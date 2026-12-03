package com.parksh.budgetmanage.parser

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat

/**
 * 금액은 통화의 최소 단위(원, 센트)로 Long 에 담는다.
 * KRW 12,340원 → 12340, USD 30.00 → 3000
 */
object Money {
    const val KRW = "KRW"

    private val zeroDecimal = setOf("KRW", "JPY", "VND", "IDR")

    fun decimals(currency: String): Int = if (currency in zeroDecimal) 0 else 2

    fun isForeign(currency: String) = currency != KRW

    fun toMinor(text: String, currency: String): Long? = runCatching {
        BigDecimal(text.replace(",", "").trim())
            .movePointRight(decimals(currency))
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    }.getOrNull()

    /** 사용자가 정한 환율(1단위당 원)로 원화 환산 */
    fun toKrw(minor: Long, currency: String, rate: Double): Long =
        BigDecimal.valueOf(minor, decimals(currency))
            .multiply(BigDecimal.valueOf(rate))
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()

    /** 입력칸에 보여 줄 숫자 (쉼표 없음). */
    fun toPlain(minor: Long, currency: String): String =
        BigDecimal.valueOf(minor, decimals(currency)).toPlainString()

    /** KRW 는 "12,340원", 외화는 "USD 30.00". */
    fun format(minor: Long, currency: String): String {
        val d = decimals(currency)
        val pattern = if (d == 0) "#,##0" else "#,##0." + "0".repeat(d)
        val number = DecimalFormat(pattern).format(BigDecimal.valueOf(minor, d))
        return if (currency == KRW) "${number}원" else "$currency $number"
    }
}
