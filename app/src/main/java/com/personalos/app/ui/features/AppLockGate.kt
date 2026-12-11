package com.personalos.app.ui.features

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.SystemClock
import android.view.WindowManager
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

private fun allowedAuthenticators(): Int =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) BIOMETRIC_WEAK or DEVICE_CREDENTIAL else BIOMETRIC_WEAK

/** True if the device has a fingerprint/face enrolled (or a screen lock on Android 11+). */
fun canUseAppLock(context: Context): Boolean =
    BiometricManager.from(context).canAuthenticate(allowedAuthenticators()) == BiometricManager.BIOMETRIC_SUCCESS

private fun authenticate(
    activity: FragmentActivity,
    isAr: Boolean,
    onSuccess: () -> Unit,
    onFailure: () -> Unit
) {
    val authenticators = allowedAuthenticators()
    if (BiometricManager.from(activity).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
        // No biometric / screen lock available any more: never trap the user outside their own data.
        onSuccess()
        return
    }
    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onFailure()
            }
        }
    )
    val builder = BiometricPrompt.PromptInfo.Builder()
        .setTitle(if (isAr) "فتح Personal OS" else "Unlock Personal OS")
        .setSubtitle(if (isAr) "أكّد هويتك للمتابعة" else "Confirm it's you to continue")
        .setAllowedAuthenticators(authenticators)
    if (authenticators and DEVICE_CREDENTIAL == 0) {
        builder.setNegativeButtonText(if (isAr) "إلغاء" else "Cancel")
    }
    prompt.authenticate(builder.build())
}

/**
 * Hides [content] behind a biometric / device-credential prompt when [enabled].
 * Re-locks after the app has been in the background for more than 30 seconds, and blocks
 * screenshots + the recent-apps thumbnail while the lock is enabled.
 */
@Composable
fun AppLockGate(
    enabled: Boolean,
    isAr: Boolean,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    var unlocked by rememberSaveable { mutableStateOf(false) }
    var lastStopAt by remember { mutableLongStateOf(0L) }
    var promptTick by remember { mutableIntStateOf(0) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, enabled) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> lastStopAt = SystemClock.elapsedRealtime()
                Lifecycle.Event.ON_START -> {
                    if (enabled && lastStopAt != 0L &&
                        SystemClock.elapsedRealtime() - lastStopAt > 30_000L
                    ) {
                        unlocked = false
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    SideEffect {
        val window = activity?.window
        if (window != null) {
            if (enabled) {
                window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    val needsAuth = enabled && !unlocked
    LaunchedEffect(needsAuth, promptTick) {
        if (needsAuth && activity != null) {
            authenticate(
                activity = activity,
                isAr = isAr,
                onSuccess = { unlocked = true },
                onFailure = { /* stay locked; user can retry with the button */ }
            )
        }
    }

    if (needsAuth) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = if (isAr) "التطبيق مقفل" else "App locked",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isAr) "بياناتك محمية بالبصمة أو قفل الجهاز." else "Your data is protected by biometrics or your device lock.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(onClick = { promptTick++ }, shape = MaterialTheme.shapes.small) {
                Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text(if (isAr) "فتح القفل" else "Unlock")
            }
        }
    } else {
        content()
    }
}
