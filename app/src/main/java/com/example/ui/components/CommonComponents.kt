package com.example.ui.components

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.export.DocumentSaveHelper
import com.example.data.media.EncodedPhoto
import com.example.data.media.PhotoProcessor
import com.example.ui.theme.SentinelColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun todayIsoDate(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun currentTimeDisplay(): String =
    SimpleDateFormat("HH:mm", Locale.US).format(Date())

fun formatIsoDateDisplay(iso: String): String {
    if (iso.length != 10) return iso
    return runCatching {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso)
        if (parsed != null) SimpleDateFormat("dd MMM yyyy", Locale.US).format(parsed) else iso
    }.getOrDefault(iso)
}

@Composable
fun StatusPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun EmptyModuleState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val colors = SentinelColors.current
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = colors.emeraldSoft,
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = colors.emeraldHeader,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun IsoDatePickerField(
    label: String,
    isoDate: String,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val context = LocalContext.current
    val openPicker = {
        val cal = Calendar.getInstance()
        runCatching {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate)
            if (parsed != null) cal.time = parsed
        }
        DatePickerDialog(
            context,
            { _, y, m, d ->
                onDateSelected(String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d))
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    OutlinedTextField(
        value = if (isoDate.isBlank()) "" else "${formatIsoDateDisplay(isoDate)} ($isoDate)",
        onValueChange = {},
        readOnly = true,
        enabled = enabled,
        label = { Text(label) },
        trailingIcon = {
            IconButton(onClick = { if (enabled) openPicker() }) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = "Pick $label")
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { openPicker() }
    )
}

@Composable
fun PhotoAttachmentsStrip(
    title: String,
    base64Photos: List<String>,
    maxPhotos: Int,
    onPickFromGallery: () -> Unit,
    onCaptureCamera: () -> Unit,
    onRemoveAt: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onRotateAt: ((Int, EncodedPhoto) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = SentinelColors.current
    var previewPhotoIndex by remember { mutableStateOf<Int?>(null) }
    var pendingSavePhotoBase64 by remember { mutableStateOf<String?>(null) }
    var isRotatingPhoto by remember { mutableStateOf(false) }

    val savePhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(DocumentSaveHelper.MIME_JPEG)
    ) { uri ->
        val b64 = pendingSavePhotoBase64
        pendingSavePhotoBase64 = null
        if (uri != null && !b64.isNullOrBlank()) {
            scope.launch {
                val res = DocumentSaveHelper.writeBase64ImageToUri(context, uri, b64)
                val msg = if (res.isSuccess) "Photo saved to device." else (res.exceptionOrNull()?.message ?: "Save failed.")
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun sharePhotoBase64(b64: String, index: Int) {
        scope.launch {
            val prefix = title.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifBlank { "EHS_Photo" }
            val fileRes = DocumentSaveHelper.createShareableImageFromBase64(
                context = context,
                base64Data = b64,
                fileNamePrefix = "${prefix}_${index + 1}"
            )
            fileRes.onSuccess { file ->
                DocumentSaveHelper.shareFile(
                    context = context,
                    file = file,
                    mimeType = DocumentSaveHelper.MIME_JPEG,
                    chooserTitle = "Share $title Photo"
                ).onFailure { err ->
                    Toast.makeText(context, err.message ?: "Unable to share photo.", Toast.LENGTH_SHORT).show()
                }
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Unable to prepare photo.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$title (${base64Photos.size}/$maxPhotos)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            if (base64Photos.isNotEmpty()) {
                Text(
                    text = "Tap photo to view or share",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.emeraldHeader
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onCaptureCamera,
                enabled = base64Photos.size < maxPhotos,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.AddAPhoto, contentDescription = "Take Photo", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Camera")
            }
            OutlinedButton(
                onClick = onPickFromGallery,
                enabled = base64Photos.size < maxPhotos,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = "Choose Photo", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Gallery")
            }
        }
        if (base64Photos.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(
                    items = base64Photos,
                    key = { index, b64 -> "${index}_${b64.length}_${b64.hashCode()}" }
                ) { index, b64 ->
                    val imgBmp = rememberDecodedBase64Image(b64, maxDimensionPx = 320)
                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(colors.mutedSurface)
                            .clickable { previewPhotoIndex = index }
                            .testTag("photo_thumb_$index")
                    ) {
                        if (imgBmp != null) {
                            Image(
                                bitmap = imgBmp,
                                contentDescription = "$title photo ${index + 1}",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                        IconButton(
                            onClick = { sharePhotoBase64(b64, index) },
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(4.dp)
                                .size(30.dp)
                                .background(colors.emeraldHeader.copy(alpha = 0.88f), CircleShape)
                                .testTag("photo_quick_share_$index")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Share photo ${index + 1}",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        IconButton(
                            onClick = { onRemoveAt(index) },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(30.dp)
                                .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Remove photo",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    val activeIdx = previewPhotoIndex
    if (activeIdx != null && activeIdx in base64Photos.indices) {
        val activeB64 = base64Photos[activeIdx]
        val activeBmp = rememberDecodedBase64Image(activeB64, maxDimensionPx = 1280)
        Dialog(
            onDismissRequest = { previewPhotoIndex = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color(0xF00B1310)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$title · Photo ${activeIdx + 1} of ${base64Photos.size}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { previewPhotoIndex = null },
                            modifier = Modifier.testTag("photo_lightbox_close")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Close photo preview", tint = Color.White)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (activeBmp != null) {
                            Image(
                                bitmap = activeBmp,
                                contentDescription = "Full-screen photo ${activeIdx + 1}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onRotateAt != null) {
                            OutlinedButton(
                                onClick = {
                                    if (!isRotatingPhoto) {
                                        isRotatingPhoto = true
                                        scope.launch {
                                            PhotoProcessor.rotateBase64Photo(activeB64, 90f)
                                                .onSuccess { rotated -> onRotateAt(activeIdx, rotated) }
                                                .onFailure { err ->
                                                    Toast.makeText(context, err.message ?: "Rotate failed.", Toast.LENGTH_SHORT).show()
                                                }
                                            isRotatingPhoto = false
                                        }
                                    }
                                },
                                enabled = !isRotatingPhoto,
                                border = BorderStroke(1.dp, Color(0xFF7ED900)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("photo_lightbox_rotate")
                            ) {
                                if (isRotatingPhoto) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF7ED900))
                                } else {
                                    Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Rotate photo 90 degrees", tint = Color(0xFF7ED900), modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Rotate", color = Color(0xFF7ED900), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Button(
                            onClick = { sharePhotoBase64(activeB64, activeIdx) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.emeraldHeader,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("photo_lightbox_share")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                pendingSavePhotoBase64 = activeB64
                                val prefix = title.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifBlank { "EHS_Photo" }
                                savePhotoLauncher.launch("${prefix}_${todayIsoDate()}_${activeIdx + 1}.jpg")
                            },
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("photo_lightbox_save")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
