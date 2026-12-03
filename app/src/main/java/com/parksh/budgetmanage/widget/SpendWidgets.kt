package com.parksh.budgetmanage.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.parksh.budgetmanage.BudgetApp
import com.parksh.budgetmanage.MainActivity
import com.parksh.budgetmanage.R
import com.parksh.budgetmanage.parser.PaymentParser
import com.parksh.budgetmanage.ui.won
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

/** 홈 화면·커버 화면 위젯 공통: 이번 달 지출, 오늘 지출, 예산 */
open class SpendWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                WidgetUpdater.updateAll(context)
            } finally {
                pending.finish()
            }
        }
    }
}

class HomeSpendWidget : SpendWidgetProvider()

class CoverSpendWidget : SpendWidgetProvider()

object WidgetUpdater {

    suspend fun updateAll(context: Context) {
        val app = context.applicationContext as BudgetApp
        val settings = app.dashboardSettings.state.value
        val today = LocalDate.now(PaymentParser.ZONE)
        val month = YearMonth.from(today)
        val monthSpend = app.repository.spendBetween(month.atDay(1), month.plusMonths(1).atDay(1), settings.includeWithdrawals)
        val todaySpend = app.repository.spendBetween(today, today.plusDays(1), settings.includeWithdrawals)
        val budget = settings.monthlyBudget

        val views = RemoteViews(context.packageName, R.layout.widget_spend).apply {
            setTextViewText(R.id.widget_title, "${month.monthValue}월 지출")
            setTextViewText(R.id.widget_amount, won(monthSpend))
            setTextViewText(R.id.widget_today, "오늘 ${won(todaySpend)}")
            setTextViewText(
                R.id.widget_budget,
                if (budget > 0) {
                    val left = budget - monthSpend
                    if (left >= 0) "예산 ${monthSpend * 100 / budget}% · ${won(left)} 남음" else "예산 ${won(-left)} 초과"
                } else {
                    ""
                },
            )
            val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
            )
        }

        val manager = AppWidgetManager.getInstance(context)
        listOf(HomeSpendWidget::class.java, CoverSpendWidget::class.java).forEach { cls ->
            val ids = manager.getAppWidgetIds(ComponentName(context, cls))
            if (ids.isNotEmpty()) manager.updateAppWidget(ids, views)
        }
    }
}
