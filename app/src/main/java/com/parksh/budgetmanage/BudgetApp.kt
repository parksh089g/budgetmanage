package com.parksh.budgetmanage

import android.app.Application
import com.parksh.budgetmanage.data.AppDatabase
import com.parksh.budgetmanage.data.AppPrefs
import com.parksh.budgetmanage.data.BudgetRepository
import com.parksh.budgetmanage.data.DashboardSettingsStore

class BudgetApp : Application() {
    val prefs: AppPrefs by lazy { AppPrefs(this) }
    val repository: BudgetRepository by lazy { BudgetRepository(AppDatabase.build(this), prefs) }
    val dashboardSettings: DashboardSettingsStore by lazy { DashboardSettingsStore(this) }
}
