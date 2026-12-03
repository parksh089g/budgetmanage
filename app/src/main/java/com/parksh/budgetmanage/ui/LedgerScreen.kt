package com.parksh.budgetmanage.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parksh.budgetmanage.data.TransactionEntity
import com.parksh.budgetmanage.data.TxType
import com.parksh.budgetmanage.parser.Money

@Composable
fun LedgerScreen(vm: BudgetViewModel, onEdit: (TransactionEntity) -> Unit) {
    val month by vm.month.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val listenerEnabled = rememberListenerEnabled()

    // 해외 결제(외화)는 단위가 달라 원화 합계와 목록에서 빼고 따로 보여 준다.
    val (domestic, foreign) = transactions.partition { !Money.isForeign(it.currency) }
    val expense = domestic.filter { it.type == TxType.EXPENSE }.sumOf { it.amount }
    val refund = domestic.filter { it.type == TxType.REFUND }.sumOf { it.amount }
    val income = domestic.filter { it.type == TxType.INCOME }.sumOf { it.amount }
    val withdrawals = domestic.filter { it.type == TxType.WITHDRAWAL }
    val byDay = domestic.groupBy { localDate(it.occurredAt) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        if (!listenerEnabled) {
            item { PermissionCard() }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = vm::previousMonth) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "이전 달")
                }
                Text("${month.year}년 ${month.monthValue}월", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = vm::nextMonth) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "다음 달")
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("이번 달 지출", style = MaterialTheme.typography.labelLarge)
                    Text(
                        won(expense - refund),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "결제 ${won(expense)} · 환불 ${won(refund)} · 수입 ${won(income)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (withdrawals.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text("결제가 아닌 출금 (지출 합계 제외)", style = MaterialTheme.typography.labelLarge)
                        Text(won(withdrawals.sumOf { it.amount }), style = MaterialTheme.typography.titleMedium)
                        Text(
                            withdrawals.groupBy { it.category }
                                .map { (c, l) -> "$c ${won(l.sumOf { it.amount })}" }
                                .joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
        if (domestic.isEmpty()) {
            item {
                Text(
                    "이번 달 내역이 없어요.\n결제 알림이 오면 자동으로 기록되고, + 버튼으로 직접 추가할 수도 있어요.",
                    modifier = Modifier.padding(24.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (foreign.isNotEmpty()) {
            item(key = "foreign-summary") {
                Card(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("해외 결제 (원화 합계 제외)", style = MaterialTheme.typography.labelLarge)
                        foreign.groupBy { it.currency }.forEach { (currency, list) ->
                            val net = list.sumOf {
                                when (it.type) {
                                    TxType.EXPENSE, TxType.WITHDRAWAL -> it.amount
                                    else -> -it.amount
                                }
                            }
                            Text(Money.format(net, currency), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
            items(foreign, key = { "f-${it.id}" }) { tx ->
                TransactionRow(tx, onClick = { onEdit(tx) }, showDate = true)
            }
        }
        byDay.forEach { (date, list) ->
            item(key = "day-$date") {
                val dayTotal = list.sumOf {
                    when (it.type) {
                        TxType.EXPENSE -> it.amount
                        TxType.REFUND -> -it.amount
                        else -> 0L
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(formatDay(date), style = MaterialTheme.typography.titleSmall)
                    Text(won(dayTotal), style = MaterialTheme.typography.titleSmall)
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
            items(list, key = { it.id }) { tx ->
                TransactionRow(tx, onClick = { onEdit(tx) })
            }
        }
    }
}

@Composable
private fun TransactionRow(tx: TransactionEntity, onClick: () -> Unit, showDate: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(tx.merchant, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val details = buildList {
                add(tx.category)
                add(if (showDate) formatDateTime(tx.occurredAt) else formatTime(tx.occurredAt))
                tx.cardName?.let { add(it) }
                if (tx.isAuto) add("자동")
                if (tx.type != TxType.EXPENSE) add(typeLabel(tx.type))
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
        Text(
            signedMoney(tx.amount, tx.currency, tx.type),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = when (tx.type) {
                TxType.EXPENSE -> ExpenseColor
                TxType.WITHDRAWAL -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> IncomeColor
            },
        )
    }
}

@Composable
private fun PermissionCard() {
    val context = LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("알림 접근 권한이 필요해요", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "결제 알림을 읽어서 자동으로 기록하려면 '결제 가계부'에 알림 접근을 허용해 주세요.\n" +
                    "허용 스위치가 회색으로 막혀 있으면 [앱 정보] → 오른쪽 위 ⋮ → '제한된 설정 허용'을 먼저 눌러 주세요.",
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }) { Text("권한 설정 열기") }
                OutlinedButton(onClick = {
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
