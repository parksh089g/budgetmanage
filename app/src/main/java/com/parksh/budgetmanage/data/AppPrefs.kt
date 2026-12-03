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
    }
}
