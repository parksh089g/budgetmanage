package com.parksh.budgetmanage.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.parksh.budgetmanage.data.RawNotificationEntity
import com.parksh.budgetmanage.data.RawStatus

private fun statusLabel(status: String) = when (status) {
    RawStatus.PARSED -> "기록됨"
    RawStatus.DUPLICATE -> "중복 합침"
    RawStatus.UNPARSED -> "읽기 실패"
    RawStatus.CANDIDATE -> "미등록 앱"
    else -> status
}

private fun statusColor(status: String) = when (status) {
    RawStatus.PARSED -> Color(0xFF1F9D6B)
    RawStatus.DUPLICATE -> Color(0xFF868E96)
    RawStatus.UNPARSED -> Color(0xFFE5484D)
    else -> Color(0xFFF08C00)
}

fun rawLogsAsText(logs: List<RawNotificationEntity>): String = logs.joinToString("\n\n") {
    "[${formatDateTime(it.postedAt)}] ${it.packageName} (${statusLabel(it.status)})\n제목: ${it.title}\n내용: ${it.text}"
}

/** 받은 결제 알림 원문. 파싱 규칙을 고칠 때 이 원문을 샘플로 쓴다. */
@Composable
fun RawLogScreen(
    logs: List<RawNotificationEntity>,
    trustedPackages: Set<String>,
    lastConnected: Long,
    onAdd: (Long) -> Unit,
    onTrust: (String) -> Unit,
    onUntrust: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Card(colors = appCardColors(), shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("알림 수신 상태", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (lastConnected > 0) "알림 읽기 연결: ${formatDateTime(lastConnected)}" else "알림 읽기가 아직 연결된 적이 없어요",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        logs.firstOrNull()?.let { "마지막 결제 알림: ${formatDateTime(it.postedAt)}" } ?: "받은 결제 알림 없음",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "결제를 했는데 여기에 안 보이면 설정 → 배터리에서 이 앱을 절전 예외로 두세요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (trustedPackages.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("직접 추가한 앱 (항상 기록)", style = MaterialTheme.typography.labelLarge)
                        trustedPackages.sorted().forEach { pkg ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(pkg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = { onUntrust(pkg) }) { Text("해제") }
                            }
                        }
                    }
                }
            }
        }
        item {
            Text(
                "결제로 보이는 알림의 원문이에요. '읽기 실패'나 잘못 읽힌 알림이 있으면 위의 [전체 복사]로 보내 주세요.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            )
        }
        if (logs.isEmpty()) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("🔔", fontSize = 40.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "아직 받은 결제 알림이 없어요",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        items(logs, key = { it.id }) { log ->
            Card(colors = appCardColors(), shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(log.sourceName ?: log.packageName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                formatDateTime(log.postedAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val color = statusColor(log.status)
                        Surface(color = color.copy(alpha = 0.15f), shape = MaterialTheme.shapes.small) {
                            Text(
                                statusLabel(log.status),
                                color = color,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SelectionContainer {
                        Column {
                            if (log.title.isNotBlank()) {
                                Text(log.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            }
                            Text(log.text, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                log.packageName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (log.status == RawStatus.CANDIDATE) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = { onAdd(log.id) }) { Text("이번만 추가") }
                            if (log.packageName !in trustedPackages) {
                                OutlinedButton(onClick = { onTrust(log.packageName) }) { Text("이 앱 항상 기록") }
                            }
                        }
                    }
                }
            }
        }
    }
}
