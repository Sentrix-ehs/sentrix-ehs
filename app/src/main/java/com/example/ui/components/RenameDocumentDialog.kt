package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.export.DocumentSaveHelper
import com.example.ui.theme.SentinelColors

/**
 * Dual-mode Export & Share dialog:
 * - When `onShareNow` and `onSaveToDevice` are supplied, gives users clear 1-tap Share (WhatsApp, Email, Drive)
 *   AND Save to Device (Android Storage Access Framework) buttons right from the dialog.
 * - Falls back cleanly to single `onConfirmFileName` for legacy callers.
 */
@Composable
fun RenameDocumentDialog(
    title: String,
    defaultFileName: String,
    extension: String,
    onDismiss: () -> Unit,
    onConfirmFileName: ((String) -> Unit)? = null,
    onShareNow: ((String) -> Unit)? = null,
    onSaveToDevice: ((String) -> Unit)? = null
) {
    val colors = SentinelColors.current
    val initialBase = remember(defaultFileName, extension) {
        val ext = extension.trim().removePrefix(".")
        defaultFileName.removeSuffix(".$ext").removeSuffix(".${ext.uppercase()}")
    }
    var fileNameInput by remember(initialBase) { mutableStateOf(initialBase) }
    val preview = DocumentSaveHelper.sanitizeFileName(fileNameInput, extension)
    val dualMode = onShareNow != null && onSaveToDevice != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = fileNameInput,
                    onValueChange = { fileNameInput = it },
                    label = { Text("Document file name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_filename_input")
                )
                Text(
                    text = "Final file: $preview",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (dualMode) {
                    Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onShareNow(preview) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.emeraldHeader,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_share_now_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onSaveToDevice(preview) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_save_device_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save", maxLines = 1)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!dualMode) {
                TextButton(
                    onClick = {
                        when {
                            onShareNow != null -> onShareNow(preview)
                            onSaveToDevice != null -> onSaveToDevice(preview)
                            onConfirmFileName != null -> onConfirmFileName(preview)
                        }
                    }
                ) {
                    Text("Continue")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
