package com.example.feature.security

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.core.common.LocalizationHelper
import com.example.core.datastore.UserSettings
import com.example.core.security.PinSecurityManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AppLockScreen(
    activity: FragmentActivity?,
    settings: UserSettings,
    pinSecurityManager: PinSecurityManager,
    onUnlocked: () -> Unit,
    onFailedAttempt: suspend () -> Pair<Int, Long> = { 0 to 0L },
    onResetLockout: suspend () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val localizedContext = LocalContext.current
    var enteredPin by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    var isVerifying by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val lockoutRemainingSeconds = ((settings.pinLockoutUntilMillis - nowMillis) / 1000L)
        .coerceAtLeast(0L)
    val isLockedOut = lockoutRemainingSeconds > 0L

    LaunchedEffect(settings.pinLockoutUntilMillis) {
        if (settings.pinLockoutUntilMillis > System.currentTimeMillis()) {
            while (System.currentTimeMillis() < settings.pinLockoutUntilMillis) {
                nowMillis = System.currentTimeMillis()
                delay(500L)
            }
            nowMillis = System.currentTimeMillis()
        }
    }

    fun triggerBiometric() {
        if (isLockedOut) return
        val host = activity ?: return
        val manager = BiometricManager.from(host)
        val canAuth = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) return
        val prompt = BiometricPrompt(
            host,
            ContextCompat.getMainExecutor(host),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    scope.launch {
                        onResetLockout()
                        onUnlocked()
                    }
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(localizedContext.getString(R.string.unlock_rentledger_title))
            .setSubtitle(localizedContext.getString(R.string.verify_identity_subtitle))
            .setNegativeButtonText(localizedContext.getString(R.string.use_pin))
            .build()
        prompt.authenticate(info)
    }

    LaunchedEffect(settings.biometricEnabled, isLockedOut) {
        if (settings.biometricEnabled && !isLockedOut) {
            triggerBiometric()
        }
    }

    fun tryVerify(pin: String) {
        if (isLockedOut || isVerifying) return
        isVerifying = true
        scope.launch {
            val matched = withContext(Dispatchers.Default) {
                pinSecurityManager.verifyPin(pin, settings.pinSaltBase64, settings.pinHashBase64)
            }
            isVerifying = false
            if (matched) {
                isError = false
                enteredPin = ""
                onResetLockout()
                onUnlocked()
            } else {
                isError = true
                enteredPin = ""
                onFailedAttempt()
                nowMillis = System.currentTimeMillis()
            }
        }
    }

    val expectedDots = settings.pinLength.coerceIn(4, 8)
    val maxAttempts = 5
    val attemptsBeforeLock = (maxAttempts - (settings.pinFailedAttempts % maxAttempts))
        .let { if (it == 0 && !isLockedOut) maxAttempts else it }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 360.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(
                            if (isLockedOut) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.primaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = stringResource(R.string.app_locked_desc),
                        tint = if (isLockedOut) MaterialTheme.colorScheme.onErrorContainer
                        else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.app_locked_title),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.app_locked_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(expectedDots) { idx ->
                        val filled = idx < enteredPin.length
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                    }
                }

                if (isLockedOut) {
                    val secsText = LocalizationHelper.toDisplayDigits(
                        lockoutRemainingSeconds.toString(),
                        settings.bengaliNumerals
                    )
                    Text(
                        text = stringResource(R.string.pin_lockout_msg, secsText),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("pin_lockout_text")
                    )
                } else if (isError) {
                    val remText = LocalizationHelper.toDisplayDigits(
                        attemptsBeforeLock.toString(),
                        settings.bengaliNumerals
                    )
                    Text(
                        text = if (settings.pinFailedAttempts > 0 && attemptsBeforeLock < maxAttempts) {
                            "${stringResource(R.string.incorrect_pin)} (${stringResource(R.string.pin_attempts_remaining, remText)})"
                        } else {
                            stringResource(R.string.incorrect_pin)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }

                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9")
                )
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { digit ->
                            val label = LocalizationHelper.toDisplayDigits(digit, settings.bengaliNumerals)
                            FilledTonalButton(
                                onClick = {
                                    if (enteredPin.length < expectedDots) {
                                        isError = false
                                        enteredPin += digit
                                    }
                                },
                                enabled = !isLockedOut,
                                modifier = Modifier.size(68.dp).testTag("pin_key_$digit"),
                                shape = CircleShape
                            ) {
                                Text(label, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { enteredPin = enteredPin.dropLast(1) },
                        enabled = !isLockedOut && enteredPin.isNotEmpty(),
                        modifier = Modifier.size(68.dp),
                        shape = CircleShape
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = stringResource(R.string.delete_digit)
                        )
                    }
                    val zeroLabel = LocalizationHelper.toDisplayDigits("0", settings.bengaliNumerals)
                    FilledTonalButton(
                        onClick = {
                            if (enteredPin.length < expectedDots) {
                                isError = false
                                enteredPin += "0"
                            }
                        },
                        enabled = !isLockedOut,
                        modifier = Modifier.size(68.dp).testTag("pin_key_0"),
                        shape = CircleShape
                    ) {
                        Text(zeroLabel, style = MaterialTheme.typography.titleLarge)
                    }
                    FilledTonalButton(
                        onClick = { tryVerify(enteredPin) },
                        enabled = !isLockedOut && !isVerifying && enteredPin.length >= 4,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.size(68.dp).testTag("pin_submit_button"),
                        shape = CircleShape
                    ) {
                        Text(stringResource(R.string.ok_label), style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (settings.biometricEnabled && activity != null && !isLockedOut) {
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = ::triggerBiometric) {
                        Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.unlock_with_biometrics))
                    }
                }
            }
        }
    }
}
