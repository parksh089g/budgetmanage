package com.parksh.budgetmanage.ui

import com.parksh.budgetmanage.data.TxType
import com.parksh.budgetmanage.parser.Money
import com.parksh.budgetmanage.parser.Categories
import com.parksh.budgetmanage.parser.PaymentParser
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val numberFormat = NumberFormat.getNumberInstance(Locale.KOREA)

fun won(amount: Long): String = numberFormat.format(amount) + "원"

fun signedMoney(amount: Long, currency: String, type: String): String = when (type) {
    TxType.EXPENSE, TxType.WITHDRAWAL -> "-" + Money.format(amount, currency)
    else -> "+" + Money.format(amount, currency)
}

/** 종류별로 고를 수 있는 카테고리 */
fun categoriesFor(type: String): List<String> = when (type) {
    TxType.WITHDRAWAL -> Categories.withdrawal
    TxType.INCOME -> Categories.income
    else -> Categories.all
}

fun cardTypeLabel(cardType: String?): String? = when (cardType) {
    "CHECK" -> "체크"
    "CREDIT" -> "신용"
    else -> null
}

fun typeLabel(type: String): String = when (type) {
    TxType.EXPENSE -> "지출"
    TxType.REFUND -> "환불"
    TxType.INCOME -> "수입"
    TxType.WITHDRAWAL -> "출금"
    else -> type
}

fun localDate(epochMillis: Long): LocalDate = Instant.ofEpochMilli(epochMillis).atZone(PaymentParser.ZONE).toLocalDate()

private val dayFormatter = DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREA)
private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.KOREA)
private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm", Locale.KOREA)

fun formatDay(date: LocalDate): String = date.format(dayFormatter)
fun formatTime(epochMillis: Long): String = Instant.ofEpochMilli(epochMillis).atZone(PaymentParser.ZONE).format(timeFormatter)
fun formatDateTime(epochMillis: Long): String = Instant.ofEpochMilli(epochMillis).atZone(PaymentParser.ZONE).format(dateTimeFormatter)
