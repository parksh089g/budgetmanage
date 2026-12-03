package com.parksh.budgetmanage.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 폰 안에만 저장하는 앱 설정: 사용자가 '항상 기록'으로 지정한 앱, 알림 리스너 연결 시각. */
class AppPrefs(context: Context) {

    private val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    private val _trusted = MutableStateFlow(prefs.getStringSet(KEY_TRUSTED, emptySet()).orEmpty().toSet())
    val trustedPackages: StateFlow<Set<String>> = _trusted.asStateFlow()

    private val _lastConnected = MutableStateFlow(prefs.getLong(KEY_LAST_CONNECTED, 0L))
    val lastConnected: StateFlow<Long> = _lastConnected.asStateFlow()

    private val _recordDeposits = MutableStateFlow(prefs.getBoolean(KEY_DEPOSITS, false))
    /** 입금 알림을 수입으로 기록할지 (기본 끔: 내 계좌 간 이체도 입금으로 오기 때문) */
    val recordDeposits: StateFlow<Boolean> = _recordDeposits.asStateFlow()

    fun setRecordDeposits(value: Boolean) {
        prefs.edit().putBoolean(KEY_DEPOSITS, value).apply()
        _recordDeposits.value = value
    }

    private val _rates = MutableStateFlow(parseRates(prefs.getString(KEY_RATES, "").orEmpty()))
    /** 통화 1단위당 원화 (사용자가 직접 입력). 예: USD → 1400.0 */
    val exchangeRates: StateFlow<Map<String, Double>> = _rates.asStateFlow()

    fun setRate(currency: String, rate: Double?) {
        val next = if (rate == null || rate <= 0) _rates.value - currency else _rates.value + (currency to rate)
        prefs.edit().putString(KEY_RATES, next.entries.joinToString(";") { "${it.key}=${it.value}" }).apply()
        _rates.value = next
    }

    private fun parseRates(text: String): Map<String, Double> =
        text.split(';').mapNotNull { e ->
            val parts = e.split('=')
            val rate = parts.getOrNull(1)?.toDoubleOrNull() ?: return@mapNotNull null
            parts[0] to rate
        }.toMap()

    private val _appLock = MutableStateFlow(prefs.getBoolean(KEY_APP_LOCK, false))
    val appLock: StateFlow<Boolean> = _appLock.asStateFlow()
    fun setAppLock(value: Boolean) {
        prefs.edit().putBoolean(KEY_APP_LOCK, value).apply()
        _appLock.value = value
    }

    private val _budgetAlerts = MutableStateFlow(prefs.getBoolean(KEY_BUDGET_ALERTS, true))
    val budgetAlerts: StateFlow<Boolean> = _budgetAlerts.asStateFlow()
    fun setBudgetAlerts(value: Boolean) {
        prefs.edit().putBoolean(KEY_BUDGET_ALERTS, value).apply()
        _budgetAlerts.value = value
    }

    /** 이 달·단계의 예산 알림을 처음 보내는 거면 true */
    @Synchronized
    fun markBudgetAlerted(key: String): Boolean {
        val sent = prefs.getStringSet(KEY_ALERTED, emptySet()).orEmpty()
        if (key in sent) return false
        prefs.edit().putStringSet(KEY_ALERTED, sent + key).apply()
        return true
    }

    var notificationPermissionAsked: Boolean
        get() = prefs.getBoolean(KEY_NOTIF_ASKED, false)
        set(value) = prefs.edit().putBoolean(KEY_NOTIF_ASKED, value).apply()

    fun trust(packageName: String) = setTrusted(_trusted.value + packageName)
    fun untrust(packageName: String) = setTrusted(_trusted.value - packageName)

    fun replaceTrusted(packages: Set<String>) = setTrusted(packages)

    private fun setTrusted(set: Set<String>) {
        prefs.edit().putStringSet(KEY_TRUSTED, set).apply()
        _trusted.value = set
    }

    fun markConnected(now: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_LAST_CONNECTED, now).apply()
        _lastConnected.value = now
    }

    companion object {
        private const val KEY_TRUSTED = "trusted_packages"
        private const val KEY_LAST_CONNECTED = "listener_last_connected"
        private const val KEY_DEPOSITS = "record_deposits"
        private const val KEY_APP_LOCK = "app_lock"
        private const val KEY_BUDGET_ALERTS = "budget_alerts"
        private const val KEY_ALERTED = "budget_alerted"
        private const val KEY_NOTIF_ASKED = "notification_permission_asked"
        private const val KEY_RATES = "exchange_rates"
    }
}
