package com.parksh.budgetmanage.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.parksh.budgetmanage.BudgetApp
import com.parksh.budgetmanage.data.RawNotificationEntity
import com.parksh.budgetmanage.data.TransactionEntity
import com.parksh.budgetmanage.data.TxType
import com.parksh.budgetmanage.data.DashboardSettings
import com.parksh.budgetmanage.parser.PaymentParser
import java.time.LocalDate
import com.parksh.budgetmanage.parser.CategoryClassifier
import android.net.Uri
import com.parksh.budgetmanage.data.BackupCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth

class BudgetViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = (app as BudgetApp).repository

    private val _month = MutableStateFlow(YearMonth.now())
    val month: StateFlow<YearMonth> = _month.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val transactions: StateFlow<List<TransactionEntity>> = _month
        .flatMapLatest { repository.observeMonth(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val rawLogs: StateFlow<List<RawNotificationEntity>> = repository.observeRawLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val learned: StateFlow<Map<String, String>> = repository.observeLearnedCategories()
        .map { list -> list.associate { it.merchantKey to it.category } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    // ---------- 대시보드 ----------
    private val settingsStore = (app as BudgetApp).dashboardSettings
    val dashboardSettings: StateFlow<DashboardSettings> = settingsStore.state

    /** 선택 기간, 비교 기간, 최근 6개월 추이를 모두 덮는 구간의 내역 */
    @OptIn(ExperimentalCoroutinesApi::class)
    val dashboardTransactions: StateFlow<List<TransactionEntity>> = settingsStore.state
        .map { it.period }
        .distinctUntilChanged()
        .flatMapLatest { period ->
            val today = LocalDate.now(PaymentParser.ZONE)
            val (start, end) = period.range(today)
            val (prevStart, _) = period.previousRange(today)
            val trendStart = today.withDayOfMonth(1).minusMonths(5)
            repository.observeRange(minOf(start, prevStart, trendStart), maxOf(end, today.withDayOfMonth(1).plusMonths(1)))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun updateDashboard(transform: (DashboardSettings) -> DashboardSettings) {
        settingsStore.update(transform)
        changed()
    }

    private fun changed() = (getApplication<Application>() as BudgetApp).onLedgerChanged()

    val appLock: StateFlow<Boolean> = (app as BudgetApp).prefs.appLock
    fun setAppLock(value: Boolean) = (getApplication<Application>() as BudgetApp).prefs.setAppLock(value)
    val budgetAlerts: StateFlow<Boolean> = (app as BudgetApp).prefs.budgetAlerts
    fun setBudgetAlerts(value: Boolean) = (getApplication<Application>() as BudgetApp).prefs.setBudgetAlerts(value)
    fun resetDashboard() = settingsStore.reset()

    // ---------- 앱 설정 · 백업 ----------
    private val prefs = (app as BudgetApp).prefs
    val trustedPackages: StateFlow<Set<String>> = prefs.trustedPackages
    val listenerLastConnected: StateFlow<Long> = prefs.lastConnected

    fun trustApp(packageName: String, onDone: (Int) -> Unit) {
        viewModelScope.launch { onDone(repository.trustApp(packageName)); changed() }
    }

    fun untrustApp(packageName: String) = repository.untrustApp(packageName)

    val recordDeposits: StateFlow<Boolean> = prefs.recordDeposits
    fun setRecordDeposits(value: Boolean) = prefs.setRecordDeposits(value)

    val exchangeRates: StateFlow<Map<String, Double>> = prefs.exchangeRates
    fun setRate(currency: String, rate: Double?) = prefs.setRate(currency, rate)

    fun restore(tx: TransactionEntity) {
        viewModelScope.launch { repository.restore(tx); changed() }
    }

    private val resolver get() = getApplication<Application>().contentResolver

    fun exportBackup(uri: Uri, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val msg = runCatching {
                val data = repository.exportBackup()
                withContext(Dispatchers.IO) {
                    resolver.openOutputStream(uri)!!.use { it.write(BackupCodec.toJson(data).toByteArray()) }
                }
                "내역 ${data.transactions.size}건을 백업했어요"
            }.getOrElse { "백업 실패: ${it.message}" }
            onResult(msg)
        }
    }

    fun exportCsv(uri: Uri, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val msg = runCatching {
                val data = repository.exportBackup()
                withContext(Dispatchers.IO) {
                    resolver.openOutputStream(uri)!!.use {
                        it.write(BackupCodec.toCsv(data.transactions, ::formatDateTime).toByteArray())
                    }
                }
                "내역 ${data.transactions.size}건을 CSV로 저장했어요"
            }.getOrElse { "CSV 저장 실패: ${it.message}" }
            onResult(msg)
        }
    }

    fun importBackup(uri: Uri, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val msg = runCatching {
                val text = withContext(Dispatchers.IO) {
                    resolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
                }
                val data = withContext(Dispatchers.Default) { BackupCodec.fromJson(text) }
                val added = repository.importBackup(data)
                changed()
                "백업에서 ${added}건을 불러왔어요 (이미 있는 ${data.transactions.size - added}건은 건너뜀)"
            }.getOrElse { "불러오기 실패: ${it.message}" }
            onResult(msg)
        }
    }

    fun previousMonth() = _month.update { it.minusMonths(1) }
    fun nextMonth() = _month.update { it.plusMonths(1) }

    fun suggestCategory(merchant: String, type: String): String =
        when (type) {
            TxType.WITHDRAWAL -> CategoryClassifier.classifyWithdrawal(merchant, "", learned.value)
            TxType.INCOME -> CategoryClassifier.classifyIncome(merchant, "", learned.value)
            else -> CategoryClassifier.classifyPayment(merchant, learned.value)
        }

    fun save(tx: TransactionEntity, remember: Boolean = true) {
        viewModelScope.launch { repository.save(tx, remember); changed() }
    }

    /** 결제수단(카드 이름)별 체크/신용 등록 현황. 등록 안 한 카드는 null */
    val paymentMethods: StateFlow<Map<String, String?>> =
        combine(repository.observeCardNames(), repository.observePaymentMethods()) { names, methods ->
            val registered = methods.associate { it.cardName to it.cardType }
            (names + registered.keys).distinct().sorted().associateWith { registered[it] }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val recentTransactions: StateFlow<List<TransactionEntity>> = repository.observeRecent()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun setCardType(cardName: String, cardType: String?) {
        viewModelScope.launch { repository.setCardType(cardName, cardType); changed() }
    }

    fun delete(tx: TransactionEntity) {
        viewModelScope.launch { repository.delete(tx); changed() }
    }

    fun addFromRaw(rawId: Long) {
        viewModelScope.launch { repository.addFromRaw(rawId); changed() }
    }

    fun clearRawLogs() {
        viewModelScope.launch { repository.clearRawLogs() }
    }
}
