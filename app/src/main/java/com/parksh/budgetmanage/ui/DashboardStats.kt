package com.parksh.budgetmanage.ui

import com.parksh.budgetmanage.data.DashboardSettings
import com.parksh.budgetmanage.data.TransactionEntity
import com.parksh.budgetmanage.data.TxType
import com.parksh.budgetmanage.data.UNKNOWN_MERCHANT
import com.parksh.budgetmanage.parser.Money
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

data class MerchantStat(val name: String, val category: String, val amount: Long, val count: Int)

data class DashboardStats(
    val periodLabel: String,
    val spend: Long,
    val previousSpend: Long,
    val count: Int,
    val days: Int,
    val byCategory: List<Pair<String, Long>>,
    val monthly: List<Pair<YearMonth, Long>>,
    val daily: List<Pair<LocalDate, Long>>,
    val topMerchants: List<MerchantStat>,
    val byMethod: List<Pair<String, Long>>,
    val byWeekday: List<Pair<DayOfWeek, Long>>,
    val withdrawals: List<Pair<String, Long>>,
    val overseas: List<Pair<String, Long>>,
    val thisMonthSpend: Long,
    val daysLeftInMonth: Int,
)

/** 지출 합계에 들어가는 금액. 환불은 빼고, 출금은 설정에 따라, 해외 결제는 단위가 달라 제외. */
private fun spendValue(tx: TransactionEntity, includeWithdrawals: Boolean): Long? {
    if (Money.isForeign(tx.currency)) return null
    return when (tx.type) {
        TxType.EXPENSE -> tx.amount
        TxType.REFUND -> -tx.amount
        TxType.WITHDRAWAL -> if (includeWithdrawals) tx.amount else null
        else -> null
    }
}

fun computeDashboardStats(all: List<TransactionEntity>, settings: DashboardSettings, today: LocalDate): DashboardStats {
    val include = settings.includeWithdrawals
    val (start, end) = settings.period.range(today)
    val (prevStart, prevEnd) = settings.period.previousRange(today)

    fun inRange(tx: TransactionEntity, s: LocalDate, e: LocalDate): Boolean {
        val d = localDate(tx.occurredAt)
        return !d.isBefore(s) && d.isBefore(e)
    }

    val period = all.filter { inRange(it, start, end) }
    val spendTx = period.mapNotNull { tx -> spendValue(tx, include)?.let { tx to it } }
    val spend = spendTx.sumOf { it.second }
    val previousSpend = all.filter { inRange(it, prevStart, prevEnd) }.sumOf { spendValue(it, include) ?: 0L }

    val lastDay = minOf(end.minusDays(1), today)
    val days = (ChronoUnit.DAYS.between(start, lastDay) + 1).toInt().coerceAtLeast(1)

    val byCategory = spendTx.groupBy { it.first.category }
        .map { (c, l) -> c to l.sumOf { it.second } }
        .filter { it.second > 0 }
        .sortedByDescending { it.second }

    val thisMonth = YearMonth.from(today)
    val monthly = (5 downTo 0).map { back ->
        val ym = thisMonth.minusMonths(back.toLong())
        ym to all.filter { YearMonth.from(localDate(it.occurredAt)) == ym }.sumOf { spendValue(it, include) ?: 0L }
    }

    val dailyMap = spendTx.groupBy { localDate(it.first.occurredAt) }.mapValues { (_, l) -> l.sumOf { it.second } }
    val daily = generateSequence(start) { it.plusDays(1) }
        .takeWhile { !it.isAfter(lastDay) }
        .map { it to (dailyMap[it] ?: 0L) }
        .toList()

    val topMerchants = spendTx.filter { it.first.merchant != UNKNOWN_MERCHANT }
        .groupBy { it.first.merchant }
        .map { (m, l) -> MerchantStat(m, l.first().first.category, l.sumOf { it.second }, l.size) }
        .filter { it.amount > 0 }
        .sortedByDescending { it.amount }
        .take(5)

    val byMethod = spendTx.groupBy { it.first.cardName ?: it.first.sourceName ?: "직접 입력" }
        .map { (m, l) -> m to l.sumOf { it.second } }
        .filter { it.second > 0 }
        .sortedByDescending { it.second }

    val byWeekday = DayOfWeek.entries.map { dow ->
        dow to spendTx.filter { localDate(it.first.occurredAt).dayOfWeek == dow }.sumOf { it.second }
    }

    val withdrawals = period.filter { it.type == TxType.WITHDRAWAL && !Money.isForeign(it.currency) }
        .groupBy { it.category }
        .map { (c, l) -> c to l.sumOf { it.amount } }
        .sortedByDescending { it.second }

    val overseas = period.filter { Money.isForeign(it.currency) }
        .groupBy { it.currency }
        .map { (c, l) ->
            c to l.sumOf {
                when (it.type) {
                    TxType.REFUND, TxType.INCOME -> -it.amount
                    else -> it.amount
                }
            }
        }

    val thisMonthSpend = all.filter { YearMonth.from(localDate(it.occurredAt)) == thisMonth }
        .sumOf { spendValue(it, include) ?: 0L }

    return DashboardStats(
        periodLabel = settings.period.label,
        spend = spend,
        previousSpend = previousSpend,
        count = spendTx.count { it.first.type == TxType.EXPENSE || it.first.type == TxType.WITHDRAWAL },
        days = days,
        byCategory = byCategory,
        monthly = monthly,
        daily = daily,
        topMerchants = topMerchants,
        byMethod = byMethod,
        byWeekday = byWeekday,
        withdrawals = withdrawals,
        overseas = overseas,
        thisMonthSpend = thisMonthSpend,
        daysLeftInMonth = thisMonth.lengthOfMonth() - today.dayOfMonth + 1,
    )
}

/** 차트 라벨용 짧은 금액: 12.3만, 4,500 */
fun shortWon(amount: Long): String = when {
    amount >= 100_000_000 -> String.format("%.1f억", amount / 100_000_000.0)
    amount >= 10_000 -> String.format("%.1f만", amount / 10_000.0).replace(".0만", "만")
    else -> java.text.NumberFormat.getNumberInstance(java.util.Locale.KOREA).format(amount)
}
