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
        private const val KEY_RATES = "exchange_rates"
    }
}
