package com.parksh.budgetmanage

import android.app.Application
import com.parksh.budgetmanage.notification.BudgetAlerts
import com.parksh.budgetmanage.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.parksh.budgetmanage.data.AppDatabase
import com.parksh.budgetmanage.data.AppPrefs
import com.parksh.budgetmanage.data.BudgetRepository
import com.parksh.budgetmanage.data.DashboardSettingsStore

class BudgetApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val budgetAlerts: BudgetAlerts by lazy { BudgetAlerts(this) }

    /** 내역이 바뀔 때마다 위젯을 새로 그리고 예산 알림을 확인한다. */
    fun onLedgerChanged() {
        appScope.launch {
            runCatching { WidgetUpdater.updateAll(this@BudgetApp) }
            runCatching { budgetAlerts.check() }
        }
    }

    val prefs: AppPrefs by lazy { AppPrefs(this) }
    val repository: BudgetRepository by lazy { BudgetRepository(AppDatabase.build(this), prefs) }
    val dashboardSettings: DashboardSettingsStore by lazy { DashboardSettingsStore(this) }
}
