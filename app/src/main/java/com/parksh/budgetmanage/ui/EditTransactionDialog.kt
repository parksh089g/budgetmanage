package com.parksh.budgetmanage.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.parksh.budgetmanage.data.TransactionEntity
import com.parksh.budgetmanage.data.TxType
import com.parksh.budgetmanage.data.UNKNOWN_MERCHANT
import com.parksh.budgetmanage.parser.CardTypes
import com.parksh.budgetmanage.parser.Categories
import com.parksh.budgetmanage.parser.Money
import com.parksh.budgetmanage.parser.PaymentParser
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun EditTransactionDialog(
    initial: TransactionEntity,
    suggestCategory: (merchant: String, type: String) -> String,
    onDismiss: () -> Unit,
    onSave: (tx: TransactionEntity, remember: Boolean) -> Unit,
    recent: List<TransactionEntity> = emptyList(),
    registeredCardTypes: Map<String, String?> = emptyMap(),
    onDelete: (TransactionEntity) -> Unit,
) {
    val context = LocalContext.current
    val isNew = initial.id == 0L
    var type by remember { mutableStateOf(initial.type) }
    var currency by remember { mutableStateOf(initial.currency) }
    var amountText by remember {
        mutableStateOf(if (initial.amount > 0) Money.toPlain(initial.amount, initial.currency) else "")
    }
    var merchant by remember { mutableStateOf(initial.merchant.takeIf { it != UNKNOWN_MERCHANT }.orEmpty()) }
    var category by remember { mutableStateOf(initial.category) }
    var categoryTouched by remember { mutableStateOf(!isNew) }
    var cardName by remember { mutableStateOf(initial.cardName.orEmpty()) }
    var memo by remember { mutableStateOf(initial.memo) }
    var occurredAt by remember { mutableLongStateOf(initial.occurredAt) }
    var showMore by remember { mutableStateOf(initial.memo.isNotBlank() || Money.isForeign(initial.currency)) }
    var confirmDelete by remember { mutableStateOf(false) }
    var cardType by remember { mutableStateOf(initial.cardType) }
    var cardTypeTouched by remember { mutableStateOf(initial.cardType != null) }
    var rememberRule by remember { mutableStateOf(true) }
    val cardNames = remember(recent, registeredCardTypes) {
        (registeredCardTypes.keys + recent.mapNotNull { it.cardName }).filter { it.isNotBlank() }.distinct().take(8)
    }
    // 직접 입력할 때 예전 가맹점을 고르면 카테고리·결제수단을 자동으로 채운다.
    val suggestions = remember(merchant, recent) {
        if (!isNew) emptyList() else {
            val q = merchant.trim()
            recent.distinctBy { it.merchant }
                .filter { q.isEmpty() || (it.merchant.contains(q, ignoreCase = true) && it.merchant != q) }
                .take(6)
        }
    }

    val amount = Money.toMinor(amountText.ifBlank { "0" }, currency) ?: 0L
    val canSave = amount > 0 && currency.length == 3

    fun save() = onSave(
        initial.copy(
            type = type,
            amount = amount,
            currency = currency,
            merchant = merchant.trim(),
            category = category,
            cardName = cardName.trim().ifBlank { null },
            cardType = cardType,
            memo = memo.trim(),
            occurredAt = occurredAt,
        ),
        rememberRule,
    )

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().imePadding()) {
                TopAppBar(
                    title = { Text(if (isNew) "직접 입력" else "내역 수정") },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "닫기") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    // 종류
                    TypeSelector(selected = type) { t ->
                        type = t
                        val options = categoriesFor(t)
                        if (category !in options) category = suggestCategory(merchant, t)
                    }

                    // 금액
                    Column {
                        SectionLabel("금액")
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { v ->
                                val allowDot = Money.decimals(currency) > 0
                                amountText = v.filter { it.isDigit() || (allowDot && it == '.') }.take(15)
                            },
                            placeholder = { Text("0", style = MaterialTheme.typography.headlineMedium) },
                            suffix = { Text(if (currency == Money.KRW) "원" else currency, style = MaterialTheme.typography.titleLarge) },
                            textStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            supportingText = { if (amount > 0) Text(Money.format(amount, currency)) },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (Money.decimals(currency) > 0) KeyboardType.Decimal else KeyboardType.Number,
                            ),
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    // 사용처
                    Column {
                        SectionLabel(if (type == TxType.INCOME) "어디서 받았나요?" else "어디에 썼나요?")
                        OutlinedTextField(
                            value = merchant,
                            onValueChange = {
                                merchant = it
                                if (!categoryTouched) category = suggestCategory(it, type)
                            },
                            placeholder = { Text("예: 스타벅스, 삼성생명") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (suggestions.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                if (merchant.isBlank()) "최근 쓴 곳" else "예전에 쓴 곳",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                suggestions.forEach { s ->
                                    AssistChip(
                                        onClick = {
                                            merchant = s.merchant
                                            category = s.category
                                            categoryTouched = true
                                            if (s.type in listOf(TxType.EXPENSE, TxType.WITHDRAWAL, TxType.INCOME) && type == TxType.EXPENSE) type = s.type
                                            s.cardName?.let { cardName = it }
                                            cardType = s.cardName?.let { registeredCardTypes[it] } ?: s.cardType
                                            cardTypeTouched = cardType != null
                                        },
                                        label = { Text("${categoryStyle(s.category).emoji} ${s.merchant}") },
                                    )
                                }
                            }
                        }
                    }

                    // 카테고리
                    Column {
                        SectionLabel("카테고리")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            maxItemsInEachRow = 4,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            categoriesFor(type).forEach { c ->
                                CategoryTile(
                                    category = c,
                                    selected = category == c,
                                    modifier = Modifier.weight(1f),
                                    onClick = { category = c; categoryTouched = true },
                                )
                            }
                        }
                        if (!isNew && merchant.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "아래 '다음부터 이대로 기록'을 켜 두면 '${merchant.trim()}'은(는) 다음부터 이 카테고리로 분류돼요.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // 날짜·시간
                    Column {
                        SectionLabel("날짜")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val dt = Instant.ofEpochMilli(occurredAt).atZone(PaymentParser.ZONE)
                                    DatePickerDialog(context, { _, y, m, d ->
                                        occurredAt = dt.with(LocalDate.of(y, m + 1, d)).toInstant().toEpochMilli()
                                    }, dt.year, dt.monthValue - 1, dt.dayOfMonth).show()
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(formatDay(localDate(occurredAt)))
                            }
                            OutlinedButton(onClick = {
                                val dt = Instant.ofEpochMilli(occurredAt).atZone(PaymentParser.ZONE)
                                TimePickerDialog(context, { _, h, min ->
                                    occurredAt = dt.withHour(h).withMinute(min).toInstant().toEpochMilli()
                                }, dt.hour, dt.minute, true).show()
                            }) { Text(formatTime(occurredAt)) }
                        }
                    }

                    // 결제수단 · 체크/신용
                    if (type == TxType.EXPENSE || type == TxType.REFUND) {
                        Column {
                            SectionLabel("결제수단")
                            OutlinedTextField(
                                value = cardName,
                                onValueChange = {
                                    cardName = it
                                    // 등록해 둔 결제수단이면 체크/신용을 그대로 따른다.
                                    registeredCardTypes[it.trim()]?.let { t -> cardType = t; cardTypeTouched = true }
                                },
                                placeholder = { Text("예: 광주카드") },
                                singleLine = true,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (cardNames.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    cardNames.forEach { name ->
                                        FilterChip(
                                            selected = cardName.trim() == name,
                                            onClick = {
                                                cardName = name
                                                registeredCardTypes[name]?.let { t -> cardType = t; cardTypeTouched = true }
                                            },
                                            label = { Text(name) },
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("구분", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                listOf(CardTypes.CHECK to "체크카드", CardTypes.CREDIT to "신용카드", null to "모름").forEach { (value, label) ->
                                    FilterChip(
                                        selected = cardType == value,
                                        onClick = { cardType = value; cardTypeTouched = true },
                                        label = { Text(label) },
                                    )
                                }
                            }
                        }
                    }

                    // 추가 정보
                    Column {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .clickable { showMore = !showMore }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("메모 · 통화", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Icon(
                                if (showMore) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                contentDescription = if (showMore) "접기" else "펼치기",
                            )
                        }
                        if (showMore) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedTextField(
                                    value = memo,
                                    onValueChange = { memo = it },
                                    label = { Text("메모") },
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = currency,
                                    onValueChange = { v ->
                                        val code = v.filter { it.isLetter() }.uppercase().take(3)
                                        currency = code
                                        if (code.length == 3 && Money.decimals(code) == 0) {
                                            amountText = amountText.substringBefore('.')
                                        }
                                    },
                                    label = { Text("통화") },
                                    supportingText = { Text("원화는 KRW. USD·JPY 등은 '해외' 탭에 따로 모여요.") },
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    // 내가 고친 내용을 규칙으로 기억할지
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { rememberRule = !rememberRule },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = rememberRule, onCheckedChange = { rememberRule = it })
                        Column(Modifier.weight(1f)) {
                            Text("다음부터 이대로 기록", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "같은 가맹점은 이 이름·카테고리로, 같은 결제수단은 이 체크/신용 구분으로 자동 기록해요. 지난 자동 내역에도 적용돼요.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (initial.isAuto) {
                        Text(
                            "🔔 ${initial.sourceName ?: initial.sourcePackage.orEmpty()} 알림에서 자동으로 기록됐어요",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (!isNew) {
                        TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("이 내역 삭제", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                // 하단 고정 저장 버튼
                Button(
                    onClick = { save() },
                    enabled = canSave,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .height(54.dp),
                ) { Text("저장", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("내역을 삭제할까요?") },
            text = { Text("${initial.merchant} ${Money.format(initial.amount, initial.currency)}") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete(initial) }) {
                    Text("삭제", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("취소") } },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun TypeSelector(selected: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
    ) {
        listOf(TxType.EXPENSE, TxType.REFUND, TxType.INCOME, TxType.WITHDRAWAL).forEach { t ->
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
                    typeLabel(t),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CategoryTile(category: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = if (selected) {
            androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        } else {
            appCardColors()
        },
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CategoryIcon(category, size = 36.dp)
            Spacer(Modifier.height(4.dp))
            Text(
                category,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}
