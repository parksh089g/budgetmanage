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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.input.KeyboardType
import com.parksh.budgetmanage.parser.Money
import com.parksh.budgetmanage.parser.CardTypes
import androidx.compose.material3.FilterChip
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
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
    var showBackup by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val recordDeposits by vm.recordDeposits.collectAsStateWithLifecycle()
    val appLock by vm.appLock.collectAsStateWithLifecycle()
    val paymentMethods by vm.paymentMethods.collectAsStateWithLifecycle()
    val recentTransactions by vm.recentTransactions.collectAsStateWithLifecycle()
    val budgetAlerts by vm.budgetAlerts.collectAsStateWithLifecycle()
    val rates by vm.exchangeRates.collectAsStateWithLifecycle()
    val monthTransactions by vm.transactions.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val trusted by vm.trustedPackages.collectAsStateWithLifecycle()
    val lastConnected by vm.listenerLastConnected.collectAsStateWithLifecycle()
    val toast: (String) -> Unit = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    val today = java.time.LocalDate.now()
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { vm.exportBackup(it, toast) }
    }
    val saveCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let { vm.exportCsv(it, toast) }
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.importBackup(it, toast) }
    }
    val dashboardSettings by vm.dashboardSettings.collectAsStateWithLifecycle()
    val rawLogs by vm.rawLogs.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tab.label, style = MaterialTheme.typography.headlineSmall) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                actions = {
                    if (tab == Tab.LEDGER) {
                        TextButton(onClick = { showBackup = true }) { Text("⚙️ 설정") }
                    }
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
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (tab) {
                Tab.LEDGER -> LedgerScreen(vm, onEdit = { editing = it })
                Tab.DASHBOARD -> DashboardScreen(vm, onEditSettings = { editingDashboard = true })
                Tab.LOG -> RawLogScreen(
                    logs = rawLogs,
                    trustedPackages = trusted,
                    lastConnected = lastConnected,
                    onAdd = vm::addFromRaw,
                    onTrust = { pkg -> vm.trustApp(pkg) { n -> toast("이제 이 앱의 결제 알림을 자동으로 기록해요 (지난 알림 ${n}건 추가)") } },
                    onUntrust = vm::untrustApp,
                )
            }
        }
    }

    if (showBackup) {
        val currencies = (listOf("USD", "JPY", "EUR") + rates.keys +
            monthTransactions.map { it.currency }.filter { Money.isForeign(it) }).distinct()
        AlertDialog(
            onDismissRequest = { showBackup = false },
            title = { Text("설정") },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("기록", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("입금을 수입으로 기록", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "급여 같은 입금 알림을 수입으로 남겨요. 내 계좌끼리 옮긴 돈도 입금으로 잡힐 수 있어요.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = recordDeposits, onCheckedChange = vm::setRecordDeposits)
                    }

                    HorizontalDivider()
                    Text("결제수단 (체크/신용)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "카드마다 한 번만 정해 두면 지난 내역과 앞으로 들어오는 내역에 모두 적용돼요. 알림에 '체크'·'신용'이 적혀 있으면 자동으로 구분해요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (paymentMethods.isEmpty()) {
                        Text("아직 기록된 결제수단이 없어요", style = MaterialTheme.typography.bodySmall)
                    }
                    paymentMethods.forEach { (name, type) ->
                        Column {
                            Text(name, style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(CardTypes.CHECK to "체크", CardTypes.CREDIT to "신용").forEach { (value, label) ->
                                    FilterChip(
                                        selected = type == value,
                                        onClick = { vm.setCardType(name, if (type == value) null else value) },
                                        label = { Text(label) },
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider()
                    Text("보안 · 알림", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    SettingSwitch(
                        title = "앱 잠금 (지문)",
                        description = "앱을 열 때 지문이나 화면 잠금으로 확인해요",
                        checked = appLock,
                        onCheckedChange = { on ->
                            if (on && !com.parksh.budgetmanage.MainActivity.canLock(context)) {
                                toast("폰 설정에서 지문이나 화면 잠금을 먼저 등록해 주세요")
                            } else {
                                vm.setAppLock(on)
                            }
                        },
                    )
                    SettingSwitch(
                        title = "예산 알림",
                        description = "대시보드에서 정한 월 예산의 80%, 100%를 넘으면 알려 줘요",
                        checked = budgetAlerts,
                        onCheckedChange = vm::setBudgetAlerts,
                    )

                    HorizontalDivider()
                    Text("해외 결제 환율 (1단위당 원)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "직접 넣은 환율로만 원화를 어림해 보여 줘요. 인터넷으로 환율을 가져오지 않아요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    currencies.forEach { c ->
                        var text by remember(c) { mutableStateOf(rates[c]?.let { r -> if (r % 1.0 == 0.0) r.toLong().toString() else r.toString() }.orEmpty()) }
                        OutlinedTextField(
                            value = text,
                            onValueChange = { v ->
                                text = v.filter { it.isDigit() || it == '.' }.take(10)
                                vm.setRate(c, text.toDoubleOrNull())
                            },
                            label = { Text(c) },
                            placeholder = { Text(if (c == "JPY") "예: 9.3" else "예: 1400") },
                            suffix = { Text("원") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    HorizontalDivider()
                    Text("백업", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "파일은 폰 저장공간(또는 고른 위치)에만 저장돼요. 폰을 바꾸거나 앱을 다시 설치할 때 백업 파일을 옮겨서 불러오면 돼요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FilledTonalButton(
                        onClick = { showBackup = false; saveBackup.launch("가계부_백업_$today.json") },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("백업 파일 저장") }
                    FilledTonalButton(
                        onClick = { showBackup = false; openBackup.launch(arrayOf("application/json", "application/octet-stream", "*/*")) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("백업 파일 불러오기") }
                    OutlinedButton(
                        onClick = { showBackup = false; saveCsv.launch("가계부_$today.csv") },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("엑셀용 CSV로 내보내기") }
                }
            },
            confirmButton = { TextButton(onClick = { showBackup = false }) { Text("닫기") } },
        )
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
            onSave = { t, rememberRule -> vm.save(t, rememberRule); editing = null },
            recent = recentTransactions,
            registeredCardTypes = paymentMethods.filterValues { it != null },
            onDelete = { tx ->
                vm.delete(tx)
                editing = null
                scope.launch {
                    val result = snackbar.showSnackbar(
                        "'${tx.merchant}' 내역을 삭제했어요",
                        actionLabel = "되돌리기",
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) vm.restore(tx)
                }
            },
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

@Composable
private fun SettingSwitch(title: String, description: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
