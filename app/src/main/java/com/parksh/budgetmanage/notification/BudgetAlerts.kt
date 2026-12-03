package com.parksh.budgetmanage.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.parksh.budgetmanage.BudgetApp
import com.parksh.budgetmanage.MainActivity
import com.parksh.budgetmanage.R
import com.parksh.budgetmanage.parser.PaymentParser
import com.parksh.budgetmanage.ui.won
import java.time.LocalDate
import java.time.YearMonth

/** 월 예산의 80%, 100%를 넘으면 한 달에 한 번씩 폰 알림을 띄운다. */
class BudgetAlerts(private val app: BudgetApp) {

    suspend fun check() {
        val settings = app.dashboardSettings.state.value
        val budget = settings.monthlyBudget
        if (budget <= 0 || !app.prefs.budgetAlerts.value) return

        val month = YearMonth.from(LocalDate.now(PaymentParser.ZONE))
        val spent = app.repository.spendBetween(month.atDay(1), month.plusMonths(1).atDay(1), settings.includeWithdrawals)
        val level = when {
            spent >= budget -> 100
            spent * 10 >= budget * 8 -> 80
            else -> return
        }
        // 100%를 넘었으면 80% 알림은 건너뛴다.
        if (!app.prefs.markBudgetAlerted("$month-$level")) return
        if (level == 100) app.prefs.markBudgetAlerted("$month-80")

        val title = if (level == 100) "이번 달 예산을 넘었어요" else "이번 달 예산의 80%를 썼어요"
        val text = if (level == 100) {
            "${won(spent)} 사용 · 예산보다 ${won(spent - budget)} 더 썼어요"
        } else {
            "${won(spent)} 사용 · ${won(budget - spent)} 남았어요"
        }
        notify(title, text)
    }

    private fun notify(title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "예산 알림", NotificationManager.IMPORTANCE_DEFAULT)
            app.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val intent = Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val notification = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_wallet)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(PendingIntent.getActivity(app, 1, intent, PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(app).notify(NOTIFICATION_ID, notification)
    }

    companion object {
        private const val CHANNEL_ID = "budget"
        private const val NOTIFICATION_ID = 1001
    }
}
