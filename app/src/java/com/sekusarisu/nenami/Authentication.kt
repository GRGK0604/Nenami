package com.sekusarisu.nenami

import android.app.Activity
import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

@Composable
internal fun rememberAuthentication(
    onError: () -> Unit = {},
    onSuccess: () -> Unit
): () -> Unit {
    val activity = LocalActivity.current as FragmentActivity
    // 旋转时系统凭据页面可能仍在前台，只恢复等待状态，不保存认证结果。
    var awaitingCredential by rememberSaveable { mutableStateOf(false) }
    val credential = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        awaitingCredential = false
        if (it.resultCode == Activity.RESULT_OK) onSuccess() else onError()
    }
    val title = activity.getString(R.string.biometric_prompt_title)
    val subtitle = activity.getString(R.string.biometric_prompt_subtitle)
    fun unavailable() {
        Toast.makeText(activity, R.string.biometric_unavailable, Toast.LENGTH_LONG).show()
        onError()
    }
    return authenticate@{
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            if (awaitingCredential) return@authenticate
            // Android 9 和 10 不支持强生物识别与设备凭据的组合，使用系统锁屏凭据。
            val keyguard = activity.getSystemService(KeyguardManager::class.java)
            @Suppress("DEPRECATION")
            val intent = keyguard.createConfirmDeviceCredentialIntent(title, subtitle)
            if (intent == null) return@authenticate unavailable()
            awaitingCredential = true
            try {
                credential.launch(intent)
            } catch (_: ActivityNotFoundException) {
                awaitingCredential = false
                unavailable()
            }
        } else {
            val methods = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            if (BiometricManager.from(activity).canAuthenticate(methods) == BiometricManager.BIOMETRIC_SUCCESS) {
                val callback = object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onError()
                }
                val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback)
                prompt.authenticate(
                    BiometricPrompt.PromptInfo.Builder()
                        .setTitle(title)
                        .setSubtitle(subtitle)
                        .setAllowedAuthenticators(methods)
                        .build()
                )
            } else {
                unavailable()
            }
        }
    }
}
