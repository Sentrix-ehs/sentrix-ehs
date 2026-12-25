package com.example.ui.security

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.compose.ui.unit.sp
import com.example.ui.assistant.CompactMascotWelcomePill
import com.example.ui.components.HseAmbientBackground
import com.example.ui.components.SentinelBrandEmblem
import com.example.ui.components.SentrixBrandWordmark
import com.example.ui.theme.SentinelColors

@Composable
fun BiometricLockScreen(
    activity: FragmentActivity,
    userName: String,
    userEmail: String,
    onUnlocked: () -> Unit,
    onSignOut: () -> Unit
) {
    val colors = SentinelColors.current
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun triggerPrompt() {
        errorMessage = null
        BiometricLockManager.authenticate(
            activity = activity,
            onSuccess = onUnlocked,
            onError = { msg -> errorMessage = msg }
        )
    }

    LaunchedEffect(Unit) {
        triggerPrompt()
    }

    HseAmbientBackground(darkVariant = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp)
                .widthIn(max = 440.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            SentinelBrandEmblem(size = 92.dp)
            Spacer(Modifier.height(14.dp))
            SentrixBrandWordmark(fontSize = 26.sp, darkBackground = true)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "App Locked",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.85f)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = userName.ifBlank { userEmail },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.darkGlowAccent,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(18.dp))

            CompactMascotWelcomePill(
                title = "Welcome back, ${userName.substringBefore(" ").ifBlank { "Safety Lead" }}!",
                subtitle = "Verify your fingerprint to resume live SENTRIX operations.",
                darkVariant = true
            )

            Spacer(Modifier.height(18.dp))

            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.96f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = colors.emeraldSoft,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fingerprint,
                            contentDescription = "Fingerprint Security",
                            tint = colors.emeraldHeader,
                            modifier = Modifier.padding(14.dp)
                        )
                    }

                    Text(
                        text = "Biometric Protection Active",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.emeraldHeader
                    )
                    Text(
                        text = "Touch your fingerprint sensor or use your device screen lock to continue.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF475569),
                        textAlign = TextAlign.Center
                    )

                    errorMessage?.takeIf { it.isNotBlank() }?.let { errText ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = Color(0xFFFEE2E2),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errText,
                                color = Color(0xFFB91C1C),
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Button(
                        onClick = { triggerPrompt() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.emeraldHeader,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("biometric_unlock_button")
                    ) {
                        Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Unlock with Fingerprint", fontWeight = FontWeight.Bold)
                    }

                    TextButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("biometric_sign_out_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            tint = Color(0xFF64748B),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Switch Account / Sign Out", color = Color(0xFF64748B))
                    }
                }
            }
        }
    }
}
