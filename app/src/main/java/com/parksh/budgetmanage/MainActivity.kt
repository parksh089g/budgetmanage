package com.parksh.budgetmanage

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.parksh.budgetmanage.ui.BudgetRoot
import com.parksh.budgetmanage.ui.BudgetTheme
import com.parksh.budgetmanage.ui.BudgetViewModel
import com.parksh.budgetmanage.ui.LockScreen

class MainActivity : FragmentActivity() {

    private val viewModel: BudgetViewModel by viewModels()
    private val prefs get() = (application as BudgetApp).prefs

    /** 앱 잠금이 켜져 있으면 처음 열 때와 30초 넘게 나갔다 올 때 잠근다. */
    private var locked by mutableStateOf(false)
    private var backgroundAt = 0L

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        locked = prefs.appLock.value && savedInstanceState == null
        setContent {
            BudgetTheme {
                if (locked) {
                    LockScreen(onUnlock = ::authenticate)
                } else {
                    BudgetRoot(viewModel)
                }
            }
        }
        askNotificationPermissionOnce()
        (application as BudgetApp).onLedgerChanged()
    }

    override fun onStop() {
        super.onStop()
        backgroundAt = SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        super.onStart()
        if (prefs.appLock.value && backgroundAt > 0 && SystemClock.elapsedRealtime() - backgroundAt > LOCK_AFTER_MS) {
            locked = true
        }
    }

    private fun askNotificationPermissionOnce() {
        if (Build.VERSION.SDK_INT < 33 || prefs.notificationPermissionAsked) return
        prefs.notificationPermissionAsked = true
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun authenticate() {
        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle("결제 가계부 잠금 해제")
            .setSubtitle("지문이나 화면 잠금으로 열어 주세요")
        if (Build.VERSION.SDK_INT >= 30) {
            builder.setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
        } else {
            builder.setAllowedAuthenticators(BIOMETRIC_WEAK).setNegativeButtonText("취소")
        }
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    locked = false
                }
            },
        )
        prompt.authenticate(builder.build())
    }

    companion object {
        private const val LOCK_AFTER_MS = 30_000L

        /** 이 폰에서 잠금을 쓸 수 있는지 (지문 또는 화면 잠금 등록 여부) */
        fun canLock(activity: android.content.Context): Boolean {
            val auth = if (Build.VERSION.SDK_INT >= 30) BIOMETRIC_WEAK or DEVICE_CREDENTIAL else BIOMETRIC_WEAK
            return BiometricManager.from(activity).canAuthenticate(auth) == BiometricManager.BIOMETRIC_SUCCESS
        }
    }
}
