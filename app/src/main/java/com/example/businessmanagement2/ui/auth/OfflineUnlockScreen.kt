package com.example.businessmanagement2.ui.auth

import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

fun Context.findFragmentActivity(): FragmentActivity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is FragmentActivity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@Composable
fun OfflineUnlockScreen(
    userEmail: String,
    userRole: String = "OWNER",
    onUnlocked: () -> Unit,
    onEmergencyAccess: () -> Unit
) {
    val context = LocalContext.current
    val keyguardManager = remember { context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager }
    val isDeviceSecure = remember { keyguardManager.isDeviceSecure }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showNoScreenLockDialog by remember { mutableStateOf(!isDeviceSecure) }

    val graphiteBg = Color(0xFF0F1115)
    val emeraldAccent = Color(0xFF10B981)

    fun launchBiometricPrompt() {
        val activity = context.findFragmentActivity() ?: return
        val executor = ContextCompat.getMainExecutor(context)

        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onUnlocked()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                errorMessage = errString.toString()
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                errorMessage = "Authentication failed. Try again."
            }
        }

        val biometricPrompt = BiometricPrompt(activity, executor, callback)

        val promptInfoBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Ruvo POS")
            .setSubtitle("Signed in as $userEmail")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            promptInfoBuilder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
        } else {
            @Suppress("DEPRECATION")
            promptInfoBuilder.setDeviceCredentialAllowed(true)
        }

        biometricPrompt.authenticate(promptInfoBuilder.build())
    }

    LaunchedEffect(isDeviceSecure) {
        if (isDeviceSecure) {
            launchBiometricPrompt()
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = graphiteBg) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Lock",
                tint = emeraldAccent,
                modifier = Modifier.size(64.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text("Offline Screen Lock", style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Spacer(modifier = Modifier.height(8.dp))
            Text("Inactivity timer expired (5+ hours offline).", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
            Spacer(modifier = Modifier.height(4.dp))
            Text("Signed in as: $userEmail", style = MaterialTheme.typography.titleSmall, color = emeraldAccent)

            Spacer(modifier = Modifier.height(24.dp))

            if ("OWNER".equals(userRole, ignoreCase = true)) {
                Surface(
                    color = Color.Yellow.copy(alpha = 0.15f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = Color.Yellow, modifier = Modifier.size(20.dp))
                        Text(
                            text = "Warning for Shop Owners: Anyone who knows this phone's PIN or pattern can unlock your account when offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Yellow
                        )
                    }
                }
            }

            if (errorMessage != null) {
                Text(errorMessage!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (isDeviceSecure) {
                Button(
                    onClick = { launchBiometricPrompt() },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = emeraldAccent)
                ) {
                    Text("Unlock with Phone PIN / Fingerprint", style = MaterialTheme.typography.titleSmall)
                }
            } else {
                Button(
                    onClick = {
                        val intent = Intent(Settings.ACTION_SECURITY_SETTINGS)
                        context.startActivity(intent)
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Yellow)
                ) {
                    Text("Set Up Phone Screen Lock", style = MaterialTheme.typography.titleSmall, color = Color.Black)
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onEmergencyAccess,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Emergency POS Access (Continue Selling)")
                }
            }
        }

        if (showNoScreenLockDialog && !isDeviceSecure) {
            AlertDialog(
                onDismissRequest = { showNoScreenLockDialog = false },
                title = { Text("No Screen Lock Found") },
                text = {
                    Text("Your phone does not have a screen lock (PIN, pattern, or fingerprint) set up. Please set one up in Android Settings to secure your shop.")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showNoScreenLockDialog = false
                            val intent = Intent(Settings.ACTION_SECURITY_SETTINGS)
                            context.startActivity(intent)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = emeraldAccent)
                    ) {
                        Text("Open Settings")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showNoScreenLockDialog = false; onEmergencyAccess() }) {
                        Text("Emergency POS")
                    }
                }
            )
        }
    }
}
