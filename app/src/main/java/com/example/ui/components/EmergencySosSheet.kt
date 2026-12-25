package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.SentinelColors

private fun launchEmergencyDialer(context: Context, phoneNumber: String) {
    val clean = phoneNumber.trim()
    if (clean.isEmpty()) return
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")).apply {
        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        Toast.makeText(context, "Unable to open phone dialer for $clean", Toast.LENGTH_SHORT).show()
    }
}

/**
 * One-Tap Site Emergency SOS Dialog.
 * Displays India national emergency numbers (112 / 108 / 101), Stop-Work Authority guidance,
 * and immediate shortcuts to log First Aid or Near Miss.
 */
@Composable
fun EmergencySosDialog(
    onOpenFirstAid: () -> Unit,
    onOpenNearMiss: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = SentinelColors.current

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = colors.openRed,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Warning, contentDescription = "Emergency SOS", tint = Color.White, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("SITE EMERGENCY SOS", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.ExtraBold)
                                Text("Stop Work · Raise Alarm · Call Emergency", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Close SOS", tint = Color.White)
                        }
                    }
                }

                // India National Emergency Numbers
                Text(
                    text = "Emergency Helplines (1-Tap Dial)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { launchEmergencyDialer(context, "112") },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.openRed),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sos_dial_112_button")
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("112 ERSS", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { launchEmergencyDialer(context, "108") },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB91C1C)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sos_dial_108_button")
                    ) {
                        Icon(Icons.Filled.LocalHospital, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("108 Amb.", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { launchEmergencyDialer(context, "101") },
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("sos_dial_101_button")
                    ) {
                        Text("101 Fire", color = colors.openRed, fontWeight = FontWeight.Bold)
                    }
                }

                // Stop Work Authority reminder
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = colors.wipAmberSoft,
                    border = BorderStroke(1.dp, colors.wipAmber.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "STOP-WORK AUTHORITY: Every team member has the right & duty to stop any unsafe activity immediately without fear of reprisal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.wipAmber,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                HorizontalDivider(color = colors.cardBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenFirstAid()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sos_log_first_aid_button")
                    ) {
                        Icon(Icons.Filled.LocalHospital, contentDescription = null, tint = colors.openRed, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Log First Aid")
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenNearMiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sos_log_near_miss_button")
                    ) {
                        Icon(Icons.Filled.ReportProblem, contentDescription = null, tint = colors.safetyOrange, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Log Near Miss")
                    }
                }
                Spacer(Modifier.height(2.dp))
            }
        }
    }
}
