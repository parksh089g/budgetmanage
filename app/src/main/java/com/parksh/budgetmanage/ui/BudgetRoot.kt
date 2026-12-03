package com.parksh.budgetmanage.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parksh.budgetmanage.data.TransactionEntity
import com.parksh.budgetmanage.data.TxType
import com.parksh.budgetmanage.parser.Categories

private enum class Tab(val label: String, val emoji: String) {
    LEDGER("가계부", "🧾"),
    DASHBOARD("대시보드", "📊"),
    LOG("알림 로그", "🔔"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetRoot(vm: BudgetViewModel) {
    var tab by rememberSaveable { mutableStateOf(Tab.LEDGER) }
    var editing by remember { mutableStateOf<TransactionEntity?>(null) }
    var editingDashboard by remember { mutableStateOf(false) }
    val dashboardSettings by vm.dashboardSettings.collectAsStateWithLifecycle()
    val rawLogs by vm.rawLogs.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tab.label, style = MaterialTheme.typography.headlineSmall) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                actions = {
                    if (tab == Tab.LOG) {
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString(rawLogsAsText(rawLogs.take(50))))
                            Toast.makeText(context, "최근 알림 ${minOf(50, rawLogs.size)}건을 복사했어요", Toast.LENGTH_SHORT).show()
                        }) { Text("전체 복사") }
                        TextButton(onClick = { vm.clearRawLogs() }) { Text("비우기") }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Text(t.emoji, fontSize = 20.sp) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
        floatingActionButton = {
            if (tab == Tab.LEDGER) {
                ExtendedFloatingActionButton(
                    onClick = { editing = newTransaction() },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text("직접 입력") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (tab) {
                Tab.LEDGER -> LedgerScreen(vm, onEdit = { editing = it })
                Tab.DASHBOARD -> DashboardScreen(vm, onEditSettings = { editingDashboard = true })
                Tab.LOG -> RawLogScreen(rawLogs, onAdd = vm::addFromRaw)
            }
        }
    }

    if (editingDashboard) {
        DashboardSettingsDialog(
            settings = dashboardSettings,
            onChange = vm::updateDashboard,
            onReset = vm::resetDashboard,
            onDismiss = { editingDashboard = false },
        )
    }

    editing?.let { tx ->
        EditTransactionDialog(
            initial = tx,
            suggestCategory = vm::suggestCategory,
            onDismiss = { editing = null },
            onSave = { vm.save(it); editing = null },
            onDelete = { vm.delete(it); editing = null },
        )
    }
}

private fun newTransaction() = TransactionEntity(
    amount = 0,
    type = TxType.EXPENSE,
    merchant = "",
    category = Categories.DEFAULT,
    cardName = null,
    sourcePackage = null,
    sourceName = null,
    occurredAt = System.currentTimeMillis(),
    isAuto = false,
)
