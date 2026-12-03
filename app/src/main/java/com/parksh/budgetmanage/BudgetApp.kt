package com.parksh.budgetmanage

import android.app.Application
import com.parksh.budgetmanage.data.AppDatabase
import com.parksh.budgetmanage.data.BudgetRepository
import com.parksh.budgetmanage.data.DashboardSettingsStore

class BudgetApp : Application() {
    val repository: BudgetRepository by lazy { BudgetRepository(AppDatabase.build(this)) }
    val dashboardSettings: DashboardSettingsStore by lazy { DashboardSettingsStore(this) }
}
