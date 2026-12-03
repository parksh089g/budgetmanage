package com.parksh.budgetmanage.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.parksh.budgetmanage.data.RawNotificationEntity
import com.parksh.budgetmanage.data.RawStatus

private fun statusLabel(status: String) = when (status) {
    RawStatus.PARSED -> "기록됨"
    RawStatus.DUPLICATE -> "중복 합침"
    RawStatus.UNPARSED -> "읽기 실패"
    RawStatus.CANDIDATE -> "미등록 앱"
    else -> status
}

fun rawLogsAsText(logs: List<RawNotificationEntity>): String = logs.joinToString("\n\n") {
    "[${formatDateTime(it.postedAt)}] ${it.packageName} (${statusLabel(it.status)})\n제목: ${it.title}\n내용: ${it.text}"
}

/** 받은 결제 알림 원문. 파싱 규칙을 고칠 때 이 원문을 샘플로 쓴다. */
@Composable
fun RawLogScreen(logs: List<RawNotificationEntity>, onAdd: (Long) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                "결제로 보이는 알림의 원문이에요. '읽기 실패'나 잘못 읽힌 알림이 있으면 [전체 복사]로 복사해서 보내 주세요. 규칙을 보강할게요.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (logs.isEmpty()) {
            item { Text("아직 받은 결제 알림이 없어요.", modifier = Modifier.padding(top = 16.dp)) }
        }
        items(logs, key = { it.id }) { log ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            log.sourceName ?: log.packageName,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                        )
                        AssistChip(onClick = {}, label = { Text(statusLabel(log.status)) })
                    }
                    Text(formatDateTime(log.postedAt), style = MaterialTheme.typography.bodySmall)
                    SelectionContainer {
                        Column {
                            if (log.title.isNotBlank()) Text(log.title, fontWeight = FontWeight.SemiBold)
                            Text(log.text, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                log.packageName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (log.status == RawStatus.CANDIDATE) {
                        TextButton(onClick = { onAdd(log.id) }) { Text("가계부에 추가") }
                    }
                }
            }
        }
    }
}
