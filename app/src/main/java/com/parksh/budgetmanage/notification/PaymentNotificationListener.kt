package com.parksh.budgetmanage.notification

import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.parksh.budgetmanage.BudgetApp
import com.parksh.budgetmanage.parser.RawNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 다른 앱의 알림을 받아 결제 알림이면 가계부에 기록한다.
 * 사용자가 설정 > 알림 접근 권한에서 허용해야 동작한다.
 */
class PaymentNotificationListener : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val notification = sbn.notification ?: return
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val raw = extract(sbn, notification) ?: return
        val repository = (application as BudgetApp).repository
        scope.launch {
            runCatching { repository.ingest(raw) }
                .onSuccess { (application as BudgetApp).onLedgerChanged() }
                .onFailure { Log.w(TAG, "알림 처리 실패: ${sbn.packageName}", it) }
        }
    }

    private fun extract(sbn: StatusBarNotification, n: Notification): RawNotification? {
        val extras = n.extras ?: return null
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString("\n")
        val body = listOf(bigText, text, lines).firstOrNull { !it.isNullOrBlank() }.orEmpty()
        if (title.isBlank() && body.isBlank()) return null
        // 숫자가 하나도 없으면 금액이 있을 수 없으니 바로 버린다.
        if ((title + body).none { it.isDigit() }) return null
        return RawNotification(sbn.packageName, title, body, sbn.postTime)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        (application as BudgetApp).prefs.markConnected()
    }

    /** 삼성 절전 등으로 연결이 끊기면 다시 붙여 달라고 시스템에 요청한다. */
    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        runCatching { requestRebind(ComponentName(this, PaymentNotificationListener::class.java)) }
            .onFailure { Log.w(TAG, "재연결 요청 실패", it) }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "PaymentListener"
    }
}
