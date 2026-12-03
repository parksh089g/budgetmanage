package com.parksh.budgetmanage.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.parksh.budgetmanage.data.DashboardPeriod
import com.parksh.budgetmanage.data.DashboardSettings

/** 대시보드 맞춤 설정. 바꾸는 즉시 저장된다. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DashboardSettingsDialog(
    settings: DashboardSettings,
    onChange: ((DashboardSettings) -> DashboardSettings) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    var budgetText by remember { mutableStateOf(if (settings.monthlyBudget > 0) settings.monthlyBudget.toString() else "") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().imePadding()) {
                TopAppBar(
                    title = { Text("대시보드 맞춤 설정") },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "닫기") }
                    },
                    actions = { TextButton(onClick = { onReset(); budgetText = "" }) { Text("초기화") } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    SettingsCard("기간") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DashboardPeriod.entries.forEach { p ->
                                FilterChip(
                                    selected = settings.period == p,
                                    onClick = { onChange { it.copy(period = p) } },
                                    label = { Text(p.label) },
                                )
                            }
                        }
                    }

                    SettingsCard("계산 방식") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("출금도 지출에 포함", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "보험·적금·페이 충전 같은 출금을 합계와 차트에 넣어요",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = settings.includeWithdrawals,
                                onCheckedChange = { checked -> onChange { it.copy(includeWithdrawals = checked) } },
                            )
                        }
                    }

                    SettingsCard("월 예산") {
                        OutlinedTextField(
                            value = budgetText,
                            onValueChange = { v ->
                                budgetText = v.filter { it.isDigit() }.take(12)
                                val budget = budgetText.toLongOrNull() ?: 0L
                                onChange { it.copy(monthlyBudget = budget) }
                            },
                            placeholder = { Text("예: 1500000") },
                            suffix = { Text("원") },
                            supportingText = {
                                val b = budgetText.toLongOrNull() ?: 0L
                                Text(if (b > 0) won(b) else "비워 두면 예산 위젯에 안내만 보여요")
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    SettingsCard("위젯 (켜기·끄기, 순서)") {
                        val widgets = settings.widgets
                        widgets.forEachIndexed { index, ws ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(ws.widget.title, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        ws.widget.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    enabled = index > 0,
                                    onClick = { onChange { it.copy(widgets = it.widgets.swap(index, index - 1)) } },
                                ) { Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "위로") }
                                IconButton(
                                    enabled = index < widgets.lastIndex,
                                    onClick = { onChange { it.copy(widgets = it.widgets.swap(index, index + 1)) } },
                                ) { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "아래로") }
                                Spacer(Modifier.width(4.dp))
                                Switch(
                                    checked = ws.visible,
                                    onCheckedChange = { checked ->
                                        onChange { s ->
                                            s.copy(widgets = s.widgets.map { if (it.widget == ws.widget) it.copy(visible = checked) else it })
                                        }
                                    },
                                )
                            }
                        }
                    }
                    Text(
                        "설정은 이 폰에만 저장돼요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

private fun <T> List<T>.swap(i: Int, j: Int): List<T> {
    if (i !in indices || j !in indices) return this
    return toMutableList().also { val t = it[i]; it[i] = it[j]; it[j] = t }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(colors = appCardColors(), shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}
