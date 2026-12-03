package com.parksh.budgetmanage.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.parksh.budgetmanage.BudgetApp
import com.parksh.budgetmanage.data.RawNotificationEntity
import com.parksh.budgetmanage.data.TransactionEntity
import com.parksh.budgetmanage.data.TxType
import com.parksh.budgetmanage.parser.CategoryClassifier
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    fun previousMonth() = _month.update { it.minusMonths(1) }
    fun nextMonth() = _month.update { it.plusMonths(1) }

    fun suggestCategory(merchant: String, type: String): String =
        if (type == TxType.WITHDRAWAL) CategoryClassifier.classifyWithdrawal(merchant, "", learned.value)
        else CategoryClassifier.classifyPayment(merchant, learned.value)

    fun save(tx: TransactionEntity) {
        viewModelScope.launch { repository.save(tx) }
    }

    fun delete(tx: TransactionEntity) {
        viewModelScope.launch { repository.delete(tx) }
    }

    fun addFromRaw(rawId: Long) {
        viewModelScope.launch { repository.addFromRaw(rawId) }
    }

    fun clearRawLogs() {
        viewModelScope.launch { repository.clearRawLogs() }
    }
}
