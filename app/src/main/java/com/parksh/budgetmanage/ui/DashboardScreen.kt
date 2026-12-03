package com.parksh.budgetmanage.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parksh.budgetmanage.data.DashboardWidget
import com.parksh.budgetmanage.parser.Money
import com.parksh.budgetmanage.parser.PaymentParser
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun DashboardScreen(vm: BudgetViewModel, onEditSettings: () -> Unit) {
    val settings by vm.dashboardSettings.collectAsStateWithLifecycle()
    val transactions by vm.dashboardTransactions.collectAsStateWithLifecycle()
    val today = LocalDate.now(PaymentParser.ZONE)
    val stats = remember(transactions, settings) { computeDashboardStats(transactions, settings, today) }
    val rates by vm.exchangeRates.collectAsStateWithLifecycle()
    val visible = settings.widgets.filter { it.visible }.map { it.widget }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${settings.period.label} · " + if (settings.includeWithdrawals) "출금 포함" else "결제만",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                TextButton(onClick = onEditSettings) { Text("⚙️ 맞춤 설정") }
            }
        }
        if (visible.isEmpty()) {
            item {
                Text(
                    "표시할 위젯이 없어요. [맞춤 설정]에서 보고 싶은 위젯을 켜 주세요.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
        }
        items(visible, key = { it.name }) { widget ->
            when (widget) {
                DashboardWidget.SUMMARY -> SummaryWidget(stats)
                DashboardWidget.BUDGET -> BudgetWidget(stats, settings.monthlyBudget, onEditSettings)
                DashboardWidget.CATEGORY -> CategoryWidget(stats)
                DashboardWidget.TREND -> TrendWidget(stats)
                DashboardWidget.DAILY -> DailyWidget(stats)
                DashboardWidget.TOP_MERCHANTS -> TopMerchantsWidget(stats)
                DashboardWidget.PAYMENT_METHOD -> PaymentMethodWidget(stats)
                DashboardWidget.WEEKDAY -> WeekdayWidget(stats)
                DashboardWidget.WITHDRAWAL -> WithdrawalWidget(stats)
                DashboardWidget.OVERSEAS -> OverseasWidget(stats, rates)
                DashboardWidget.SUBSCRIPTIONS -> RecurringWidget(stats)
            }
        }
    }
}

@Composable
private fun WidgetCard(title: String, content: @Composable () -> Unit) {
    Card(colors = appCardColors(), shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun EmptyWidget() {
    Text(
        "아직 데이터가 없어요",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SummaryWidget(stats: DashboardStats) {
    WidgetCard("${stats.periodLabel} 지출") {
        Text(won(stats.spend), style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(6.dp))
        val diff = stats.spend - stats.previousSpend
        val diffText = when {
            stats.previousSpend == 0L -> "이전 기간 기록 없음"
            diff > 0 -> "이전 기간 같은 시점보다 ${won(diff)} 더 썼어요 ▲"
            diff < 0 -> "이전 기간 같은 시점보다 ${won(-diff)} 덜 썼어요 ▼"
            else -> "이전 기간과 같아요"
        }
        Text(
            diffText,
            style = MaterialTheme.typography.bodyMedium,
            color = when {
                stats.previousSpend == 0L -> MaterialTheme.colorScheme.onSurfaceVariant
                diff > 0 -> MaterialTheme.colorScheme.error
                else -> IncomeColor
            },
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatBox("결제 건수", "${stats.count}건", Modifier.weight(1f))
            StatBox("하루 평균", won(stats.spend / stats.days), Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BudgetWidget(stats: DashboardStats, budget: Long, onEditSettings: () -> Unit) {
    WidgetCard("이번 달 예산") {
        if (budget <= 0) {
            Text(
                "월 예산을 정하면 얼마나 썼는지, 남은 기간 하루에 얼마씩 쓸 수 있는지 보여 드려요.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onEditSettings) { Text("예산 설정하기") }
            return@WidgetCard
        }
        val ratio = stats.thisMonthSpend.toFloat() / budget
        val left = budget - stats.thisMonthSpend
        Row(verticalAlignment = Alignment.Bottom) {
            Text(won(stats.thisMonthSpend), style = MaterialTheme.typography.headlineSmall)
            Text(
                " / ${won(budget)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(10.dp))
        val barColor = when {
            ratio >= 1f -> MaterialTheme.colorScheme.error
            ratio >= 0.8f -> Color(0xFFF08C00)
            else -> MaterialTheme.colorScheme.primary
        }
        LinearProgressIndicator(
            progress = { ratio.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            if (left >= 0) {
                "${(ratio * 100).toInt()}% 사용 · ${won(left)} 남음 · 남은 ${stats.daysLeftInMonth}일 동안 하루 ${won(left / stats.daysLeftInMonth)}"
            } else {
                "예산을 ${won(-left)} 넘었어요"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (left >= 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun CategoryWidget(stats: DashboardStats) {
    WidgetCard("카테고리 비율 · ${stats.periodLabel}") {
        val total = stats.byCategory.sumOf { it.second }
        if (total <= 0) {
            EmptyWidget(); return@WidgetCard
        }
        val surface = MaterialTheme.colorScheme.surfaceVariant
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(140.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 22.dp.toPx()
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    val topLeft = Offset(stroke / 2, stroke / 2)
                    drawArc(surface, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
                    var startAngle = -90f
                    stats.byCategory.forEach { (category, amount) ->
                        val sweep = 360f * amount / total
                        drawArc(categoryStyle(category).color, startAngle, sweep - 1.2f, false, topLeft, arcSize, style = Stroke(stroke))
                        startAngle += sweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("총", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(shortWon(total), style = MaterialTheme.typography.titleSmall)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                stats.byCategory.take(6).forEach { (category, amount) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(categoryStyle(category).color, CircleShape))
                        Spacer(Modifier.width(6.dp))
                        Text(category, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(
                            "${amount * 100 / total}%",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                if (stats.byCategory.size > 6) {
                    Text(
                        "외 ${stats.byCategory.size - 6}개",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** 세로 막대 그래프. 마지막(현재) 막대를 강조한다. */
@Composable
private fun BarChart(
    values: List<Pair<String, Long>>,
    highlightIndex: Int = values.lastIndex,
    showValues: Boolean = true,
    labelEvery: Int = 1,
) {
    val max = values.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
    val primary = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    Column {
        Row(
            Modifier.fillMaxWidth().height(150.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(if (values.size > 12) 2.dp else 8.dp),
        ) {
            values.forEachIndexed { index, (_, value) ->
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (showValues && value > 0) {
                        Text(
                            shortWon(value),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (index == highlightIndex) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    val fraction = (value.toFloat() / max).coerceIn(0f, 1f)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(if (value > 0) fraction.coerceAtLeast(0.02f) * 0.8f else 0.01f)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(if (index == highlightIndex) primary else muted),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (values.size > 12) 2.dp else 8.dp)) {
            values.forEachIndexed { index, (label, _) ->
                Text(
                    if (index % labelEvery == 0 || index == values.lastIndex) label else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun TrendWidget(stats: DashboardStats) {
    WidgetCard("월별 추이 · 최근 6개월") {
        if (stats.monthly.all { it.second == 0L }) {
            EmptyWidget(); return@WidgetCard
        }
        BarChart(stats.monthly.map { (ym, v) -> "${ym.monthValue}월" to v })
        val avg = stats.monthly.dropLast(1).filter { it.second > 0 }.map { it.second }.average()
        if (!avg.isNaN()) {
            Spacer(Modifier.height(10.dp))
            Text(
                "지난 달까지 월평균 ${won(avg.toLong())}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DailyWidget(stats: DashboardStats) {
    WidgetCard("일별 지출 · ${stats.periodLabel}") {
        val values = stats.daily.takeLast(62)
        if (values.all { it.second == 0L }) {
            EmptyWidget(); return@WidgetCard
        }
        BarChart(
            values.map { (d, v) -> "${d.dayOfMonth}" to v },
            highlightIndex = values.indexOfLast { it.second == values.maxOf { v -> v.second } },
            showValues = false,
            labelEvery = if (values.size > 14) 7 else 1,
        )
        Spacer(Modifier.height(10.dp))
        val peak = values.maxBy { it.second }
        Text(
            "가장 많이 쓴 날: ${formatDay(peak.first)} ${won(peak.second)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TopMerchantsWidget(stats: DashboardStats) {
    WidgetCard("많이 쓴 곳 · ${stats.periodLabel}") {
        if (stats.topMerchants.isEmpty()) {
            EmptyWidget(); return@WidgetCard
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            stats.topMerchants.forEachIndexed { index, m ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${index + 1}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.width(22.dp),
                    )
                    CategoryIcon(m.category, size = 34.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${m.count}회", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(won(m.amount), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PaymentMethodWidget(stats: DashboardStats) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        WidgetCard("결제수단별 · ${stats.periodLabel}") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatBox("체크카드", won(stats.checkSpend), Modifier.weight(1f))
                StatBox("신용카드", won(stats.creditSpend), Modifier.weight(1f))
                StatBox("그 외", won(stats.otherSpend), Modifier.weight(1f))
            }
            if (stats.otherSpend > 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "'그 외'는 페이·직접 입력이거나 체크/신용을 아직 정하지 않은 카드예요. ⚙️ 설정에서 카드별로 정할 수 있어요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(14.dp))
            RankedRows(stats.byMethod, stats.spend)
        }
    }
}

@Composable
private fun RankedRows(rows: List<Pair<String, Long>>, total: Long) {
    if (rows.isEmpty()) {
        EmptyWidget(); return
    }
    val sum = total.coerceAtLeast(rows.sumOf { it.second }).coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.take(6).forEach { (name, amount) ->
            Column {
                Row {
                    Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(won(amount), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { (amount.toFloat() / sum).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RankedListWidget(title: String, rows: List<Pair<String, Long>>, total: Long) {
    WidgetCard(title) {
        if (rows.isEmpty()) {
            EmptyWidget(); return@WidgetCard
        }
        val sum = total.coerceAtLeast(rows.sumOf { it.second }).coerceAtLeast(1)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.take(6).forEach { (name, amount) ->
                Column {
                    Row {
                        Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(won(amount), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { (amount.toFloat() / sum).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekdayWidget(stats: DashboardStats) {
    WidgetCard("요일별 지출 · ${stats.periodLabel}") {
        if (stats.byWeekday.all { it.second == 0L }) {
            EmptyWidget(); return@WidgetCard
        }
        val values = stats.byWeekday.map { (dow, v) -> dow.getDisplayName(TextStyle.SHORT, Locale.KOREA) to v }
        BarChart(values, highlightIndex = values.indexOfFirst { it.second == values.maxOf { v -> v.second } })
        Spacer(Modifier.height(10.dp))
        val top = stats.byWeekday.maxBy { it.second }.first
        Text(
            "${top.getDisplayName(TextStyle.FULL, Locale.KOREA)}에 가장 많이 써요" +
                if (top == DayOfWeek.SATURDAY || top == DayOfWeek.SUNDAY) " (주말)" else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WithdrawalWidget(stats: DashboardStats) {
    WidgetCard("출금 요약 · ${stats.periodLabel}") {
        if (stats.withdrawals.isEmpty()) {
            EmptyWidget(); return@WidgetCard
        }
        Text(won(stats.withdrawals.sumOf { it.second }), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            stats.withdrawals.forEach { (category, amount) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryIcon(category, size = 30.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(category, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(won(amount), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun RecurringWidget(stats: DashboardStats) {
    WidgetCard("정기결제·구독 · 최근 6개월") {
        if (stats.recurring.isEmpty()) {
            Text(
                "아직 매달 반복되는 결제가 없어요. 두 달 이상 기록이 쌓이면 보여 드려요.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@WidgetCard
        }
        Text("매달 약 ${won(stats.recurring.sumOf { it.typicalAmount })}", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            stats.recurring.take(8).forEach { r ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryIcon(r.category, size = 34.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${r.months}개월 · 최근 ${formatDay(r.lastDate)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(won(r.typicalAmount), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun OverseasWidget(stats: DashboardStats, rates: Map<String, Double>) {
    WidgetCard("해외 결제 · ${stats.periodLabel}") {
        if (stats.overseas.isEmpty()) {
            EmptyWidget(); return@WidgetCard
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            stats.overseas.forEach { (currency, amount) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("✈️ $currency", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(Money.format(amount, currency), style = MaterialTheme.typography.titleSmall)
                        rates[currency]?.let {
                            Text(
                                "≈ " + won(Money.toKrw(amount, currency, it)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
