package com.parksh.budgetmanage.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardColors
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parksh.budgetmanage.data.TransactionEntity
import com.parksh.budgetmanage.data.TxType
import com.parksh.budgetmanage.parser.Money

/** 가계부 목록을 성격별로 나눠 본다. */
private enum class LedgerTab(val label: String) {
    SPENDING("지출"),
    WITHDRAWAL("출금"),
    OVERSEAS("해외"),
}

@Composable
fun appCardColors(): CardColors =
    CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)

@Composable
fun LedgerScreen(vm: BudgetViewModel, onEdit: (TransactionEntity) -> Unit) {
    val month by vm.month.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val listenerEnabled = rememberListenerEnabled()
    var tab by rememberSaveable { mutableStateOf(LedgerTab.SPENDING) }

    // 해외 결제(외화)는 단위가 달라 원화 합계에서 빼고, 출금은 결제가 아니라서 지출에서 뺀다.
    val (domestic, foreign) = transactions.partition { !Money.isForeign(it.currency) }
    val spending = domestic.filter { it.type != TxType.WITHDRAWAL }
    val withdrawals = domestic.filter { it.type == TxType.WITHDRAWAL }
    val expenses = spending.filter { it.type == TxType.EXPENSE }
    val expense = expenses.sumOf { it.amount }
    val refund = spending.filter { it.type == TxType.REFUND }.sumOf { it.amount }
    val income = spending.filter { it.type == TxType.INCOME }.sumOf { it.amount }
    val withdrawalTotal = withdrawals.sumOf { it.amount }

    val shown = when (tab) {
        LedgerTab.SPENDING -> spending
        LedgerTab.WITHDRAWAL -> withdrawals
        LedgerTab.OVERSEAS -> foreign
    }
    val byDay = shown.groupBy { localDate(it.occurredAt) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!listenerEnabled) {
            item { PermissionCard() }
        }
        item {
            MonthSelector(
                label = "${month.year}년 ${month.monthValue}월",
                onPrevious = vm::previousMonth,
                onNext = vm::nextMonth,
            )
        }
        item {
            SummaryCard(
                monthValue = month.monthValue,
                net = expense - refund,
                count = expenses.size,
                refund = refund,
                income = income,
                withdrawalTotal = withdrawalTotal,
                foreignText = foreignSummary(foreign),
                onWithdrawals = { tab = LedgerTab.WITHDRAWAL },
                onOverseas = { tab = LedgerTab.OVERSEAS },
            )
        }
        item {
            TabSelector(
                selected = tab,
                counts = mapOf(
                    LedgerTab.SPENDING to spending.size,
                    LedgerTab.WITHDRAWAL to withdrawals.size,
                    LedgerTab.OVERSEAS to foreign.size,
                ),
                onSelect = { tab = it },
            )
        }
        when (tab) {
            LedgerTab.SPENDING -> if (expense > 0) {
                item { CategoryBreakdown(title = "카테고리별 지출", items = expenses) }
            }
            LedgerTab.WITHDRAWAL -> {
                item {
                    InfoBanner("보험·적금·페이 충전처럼 결제가 아닌 계좌 출금이에요. 이번 달 지출 합계에는 들어가지 않아요.")
                }
                if (withdrawalTotal > 0) {
                    item { CategoryBreakdown(title = "출금 내역", items = withdrawals) }
                }
            }
            LedgerTab.OVERSEAS -> item {
                InfoBanner("해외에서 외화로 결제한 내역이에요. 단위가 달라 원화 합계와 따로 모아 보여 줘요.")
            }
        }
        if (shown.isEmpty()) {
            item { EmptyState(tab) }
        }
        byDay.forEach { (date, list) ->
            item(key = "day-$date-${tab.name}") {
                Column {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            formatDay(date),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            dayTotalText(list, tab),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Card(colors = appCardColors(), shape = MaterialTheme.shapes.large) {
                        list.forEachIndexed { index, tx ->
                            if (index > 0) {
                                HorizontalDivider(
                                    Modifier.padding(start = 70.dp, end = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                            TransactionRow(tx, onClick = { onEdit(tx) })
                        }
                    }
                }
            }
        }
    }
}

private fun foreignSummary(foreign: List<TransactionEntity>): String {
    if (foreign.isEmpty()) return "없음"
    val byCurrency = foreign.groupBy { it.currency }.map { (c, l) -> Money.format(netOf(l), c) }
    return if (byCurrency.size == 1) byCurrency.first() else "${byCurrency.first()} 외 ${byCurrency.size - 1}"
}

/** 지출·출금은 +, 환불·수입은 - 로 계산한 순 지출 */
private fun netOf(list: List<TransactionEntity>): Long = list.sumOf {
    when (it.type) {
        TxType.EXPENSE, TxType.WITHDRAWAL -> it.amount
        TxType.REFUND -> -it.amount
        else -> 0L
    }
}

private fun dayTotalText(list: List<TransactionEntity>, tab: LedgerTab): String = when (tab) {
    LedgerTab.OVERSEAS -> list.groupBy { it.currency }.map { (c, l) -> Money.format(netOf(l), c) }.joinToString(" · ")
    else -> won(netOf(list))
}

@Composable
private fun MonthSelector(label: String, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrevious) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "이전 달")
        }
        Text(label, style = MaterialTheme.typography.titleLarge)
        IconButton(onClick = onNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "다음 달")
        }
    }
}

@Composable
private fun SummaryCard(
    monthValue: Int,
    net: Long,
    count: Int,
    refund: Long,
    income: Long,
    withdrawalTotal: Long,
    foreignText: String,
    onWithdrawals: () -> Unit,
    onOverseas: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text("${monthValue}월에 쓴 돈", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(4.dp))
            Text(won(net), style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(2.dp))
            Text(
                buildString {
                    append("결제 ${count}건")
                    if (refund > 0) append(" · 환불 ${won(refund)} 제외")
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniStat("수입", won(income), Modifier.weight(1f))
                MiniStat("출금", won(withdrawalTotal), Modifier.weight(1f), onClick = onWithdrawals)
                MiniStat("해외", foreignText, Modifier.weight(1f), onClick = onOverseas)
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.7f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TabSelector(selected: LedgerTab, counts: Map<LedgerTab, Int>, onSelect: (LedgerTab) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
    ) {
        LedgerTab.entries.forEach { t ->
            val isSelected = t == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onSelect(t) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${t.label} ${counts[t] ?: 0}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CategoryBreakdown(title: String, items: List<TransactionEntity>) {
    val total = items.sumOf { it.amount }.coerceAtLeast(1)
    val rows = items.groupBy { it.category }
        .map { (c, l) -> c to l.sumOf { it.amount } }
        .sortedByDescending { it.second }
    Card(colors = appCardColors(), shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            rows.take(6).forEach { (category, amount) ->
                val fraction = amount.toFloat() / total
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryIcon(category, size = 32.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(category, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(
                                "${(fraction * 100).toInt()}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(won(amount), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = categoryStyle(category).color,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionRow(tx: TransactionEntity, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryIcon(tx.category)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                tx.merchant,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val details = buildList {
                add(formatTime(tx.occurredAt))
                add(tx.category)
                tx.cardName?.let { add(it) }
            }
            Text(
                details.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                signedMoney(tx.amount, tx.currency, tx.type),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = when (tx.type) {
                    TxType.REFUND, TxType.INCOME -> IncomeColor
                    TxType.WITHDRAWAL -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
            if (tx.type == TxType.REFUND || tx.type == TxType.INCOME || tx.memo.isNotBlank()) {
                Text(
                    if (tx.type == TxType.EXPENSE || tx.type == TxType.WITHDRAWAL) tx.memo else typeLabel(tx.type),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun InfoBanner(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun EmptyState(tab: LedgerTab) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            when (tab) {
                LedgerTab.SPENDING -> "🧾"
                LedgerTab.WITHDRAWAL -> "🏦"
                LedgerTab.OVERSEAS -> "✈️"
            },
            fontSize = 40.sp,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            when (tab) {
                LedgerTab.SPENDING -> "이번 달 결제 내역이 없어요\n결제 알림이 오면 자동으로 기록돼요"
                LedgerTab.WITHDRAWAL -> "이번 달 출금 내역이 없어요"
                LedgerTab.OVERSEAS -> "이번 달 해외 결제가 없어요"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PermissionCard() {
    val context = LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("🔔 알림 접근을 허용해 주세요", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "결제 알림을 읽어야 자동으로 기록할 수 있어요. 스위치가 막혀 있으면 [앱 정보] → ⋮ → '제한된 설정 허용'을 먼저 눌러 주세요.",
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }) { Text("권한 설정") }
                TextButton(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                    )
                }) { Text("앱 정보") }
            }
        }
    }
}

private fun isListenerEnabled(context: Context): Boolean =
    NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

/** 설정 화면에서 돌아올 때마다 권한 상태를 다시 확인한다. */
@Composable
private fun rememberListenerEnabled(): Boolean {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(isListenerEnabled(context)) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) enabled = isListenerEnabled(context)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return enabled
}
