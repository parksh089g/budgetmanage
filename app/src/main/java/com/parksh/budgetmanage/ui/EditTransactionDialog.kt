package com.parksh.budgetmanage.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.parksh.budgetmanage.data.TransactionEntity
import com.parksh.budgetmanage.data.TxType
import com.parksh.budgetmanage.data.UNKNOWN_MERCHANT
import com.parksh.budgetmanage.parser.Categories
import com.parksh.budgetmanage.parser.PaymentParser
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditTransactionDialog(
    initial: TransactionEntity,
    suggestCategory: (merchant: String, type: String) -> String,
    onDismiss: () -> Unit,
    onSave: (TransactionEntity) -> Unit,
    onDelete: (TransactionEntity) -> Unit,
) {
    val context = LocalContext.current
    val isNew = initial.id == 0L
    var type by remember { mutableStateOf(initial.type) }
    var amountText by remember { mutableStateOf(if (initial.amount > 0) initial.amount.toString() else "") }
    var merchant by remember { mutableStateOf(initial.merchant.takeIf { it != UNKNOWN_MERCHANT }.orEmpty()) }
    var category by remember { mutableStateOf(initial.category) }
    var categoryTouched by remember { mutableStateOf(!isNew) }
    var cardName by remember { mutableStateOf(initial.cardName.orEmpty()) }
    var memo by remember { mutableStateOf(initial.memo) }
    var occurredAt by remember { mutableLongStateOf(initial.occurredAt) }

    val amount = amountText.toLongOrNull() ?: 0L

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .systemBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(if (isNew) "내역 추가" else "내역 수정", style = MaterialTheme.typography.headlineSmall)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(TxType.EXPENSE, TxType.REFUND, TxType.INCOME, TxType.WITHDRAWAL).forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = {
                                type = t
                                val options = Categories.forWithdrawal(t == TxType.WITHDRAWAL)
                                if (category !in options) category = suggestCategory(merchant, t)
                            },
                            label = { Text(typeLabel(t)) },
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { v -> amountText = v.filter { it.isDigit() }.take(12) },
                    label = { Text("금액 (원)") },
                    supportingText = { if (amount > 0) Text(won(amount)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = merchant,
                    onValueChange = {
                        merchant = it
                        if (!categoryTouched) category = suggestCategory(it, type)
                    },
                    label = { Text("가맹점 / 내용") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("카테고리", style = MaterialTheme.typography.labelLarge)
                if (type == TxType.WITHDRAWAL) {
                    Text(
                        "출금은 보험·적금·충전처럼 결제가 아닌 돈의 이동이라 이번 달 지출 합계에 넣지 않아요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Categories.forWithdrawal(type == TxType.WITHDRAWAL).forEach { c ->
                        FilterChip(
                            selected = category == c,
                            onClick = { category = c; categoryTouched = true },
                            label = { Text(c) },
                        )
                    }
                }
                if (!isNew && initial.merchant != UNKNOWN_MERCHANT) {
                    Text(
                        "카테고리를 바꾸면 같은 가맹점은 다음부터 자동으로 이 카테고리로 분류돼요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val dt = Instant.ofEpochMilli(occurredAt).atZone(PaymentParser.ZONE)
                        DatePickerDialog(context, { _, y, m, d ->
                            occurredAt = dt.with(LocalDate.of(y, m + 1, d)).toInstant().toEpochMilli()
                        }, dt.year, dt.monthValue - 1, dt.dayOfMonth).show()
                    }) { Text(formatDay(localDate(occurredAt))) }
                    OutlinedButton(onClick = {
                        val dt = Instant.ofEpochMilli(occurredAt).atZone(PaymentParser.ZONE)
                        TimePickerDialog(context, { _, h, min ->
                            occurredAt = dt.withHour(h).withMinute(min).toInstant().toEpochMilli()
                        }, dt.hour, dt.minute, true).show()
                    }) { Text(formatTime(occurredAt)) }
                }

                OutlinedTextField(
                    value = cardName,
                    onValueChange = { cardName = it },
                    label = { Text("결제수단 (선택)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = memo,
                    onValueChange = { memo = it },
                    label = { Text("메모 (선택)") },
                    modifier = Modifier.fillMaxWidth(),
                )

                if (initial.isAuto) {
                    Text(
                        "알림에서 자동 기록됨 · ${initial.sourceName ?: initial.sourcePackage.orEmpty()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isNew) {
                        TextButton(onClick = { onDelete(initial) }) {
                            Text("삭제", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("취소") }
                    Button(
                        enabled = amount > 0,
                        onClick = {
                            onSave(
                                initial.copy(
                                    type = type,
                                    amount = amount,
                                    merchant = merchant.trim(),
                                    category = category,
                                    cardName = cardName.trim().ifBlank { null },
                                    memo = memo.trim(),
                                    occurredAt = occurredAt,
                                )
                            )
                        },
                    ) { Text("저장") }
                }
            }
        }
    }
}
