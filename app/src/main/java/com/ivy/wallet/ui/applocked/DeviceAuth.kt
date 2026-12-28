package com.ivy.wallet.ui.applocked

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.ivy.ui.R
import com.ivy.wallet.RootActivity

/** What the phone can do with a finger. [None]: no sensor. */
enum class Finger { None, NotEnrolled, Ready }

internal fun Context.finger(): Finger =
    when (BiometricManager.from(this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)) {
        BiometricManager.BIOMETRIC_SUCCESS -> Finger.Ready
        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> Finger.NotEnrolled
        else -> Finger.None
    }

internal fun Context.hasPhoneLock(): Boolean = getSystemService(KeyguardManager::class.java).isDeviceSecure

internal fun Context.openSecuritySettings() {
    startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
}

/** The fingerprint and the phone lock, both with the screens of Android. */
internal class DeviceAuth(
    private val activity: FragmentActivity,
    private val credentialActivity: ActivityResultLauncher<Intent>,
    private val texts: AuthTexts,
    private val callback: AuthCallback,
    private val beforePrompt: () -> Unit,
) {
    fun fingerprint(title: String) {
        callback.isCredential = false
        prompt(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setNegativeButtonText(texts.usePin)
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                .setConfirmationRequired(false)
                .build()
        )
    }

    /** The lock of the phone, for a forgotten PIN and for an app lock of 2.0. */
    fun phoneLock() {
        callback.isCredential = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            prompt(
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle(texts.unlock)
                    .setAllowedAuthenticators(BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                    .setConfirmationRequired(false)
                    .build()
            )
        } else {
            confirmCredential()
        }
    }

    @Suppress("DEPRECATION")
    private fun confirmCredential() {
        val keyguard = activity.getSystemService(KeyguardManager::class.java)
        keyguard.createConfirmDeviceCredentialIntent(texts.unlock, null)?.let(credentialActivity::launch)
    }

    private fun prompt(info: BiometricPrompt.PromptInfo) {
        beforePrompt()
        // A new one each time: the pages share one callback per activity
        BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback).authenticate(info)
    }
}

internal data class AuthTexts(val unlock: String, val usePin: String)

internal class AuthCallback(
    private val onFingerprint: () -> Unit,
    private val onPhoneLock: () -> Unit,
    private val onEnd: () -> Unit,
) : BiometricPrompt.AuthenticationCallback() {
    var isCredential = false

    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
        val type = result.authenticationType
        val wasPhoneLock = type == BiometricPrompt.AUTHENTICATION_RESULT_TYPE_DEVICE_CREDENTIAL || isCredential
        if (wasPhoneLock) onPhoneLock() else onFingerprint()
        onEnd()
    }

    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
        onEnd()
    }
}

/** A screen of Android that opens from here does not count as leaving the app. */
@Composable
internal fun rememberDeviceAuth(
    onFingerprint: () -> Unit,
    onPhoneLock: () -> Unit,
): DeviceAuth {
    val activity = LocalActivity.current as FragmentActivity
    val fingerprint by rememberUpdatedState(onFingerprint)
    val phoneLock by rememberUpdatedState(onPhoneLock)
    val root = activity as? RootActivity
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) phoneLock()
        root?.cameBack()
    }
    val texts = AuthTexts(
        unlock = stringResource(R.string.k3_lock_unlock),
        usePin = stringResource(R.string.k3_lock_use_pin),
    )
    val callback = remember(activity) {
        val created = AuthCallback({ fingerprint() }, { phoneLock() }, { root?.cameBack() })
        // Also after a rotation a prompt that is still open answers this page
        BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), created)
        created
    }
    return remember(activity, launcher, texts) {
        DeviceAuth(activity, launcher, texts, callback) { root?.leaveByWallet() }
    }
}
