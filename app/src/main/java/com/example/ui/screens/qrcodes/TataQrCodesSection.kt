package com.example.ui.screens.qrcodes

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.qrcodes.DEFAULT_TATA_QR_CATEGORIES
import com.example.data.qrcodes.TataQrCodeHelper
import com.example.data.qrcodes.TataQrCodeItem
import com.example.data.qrcodes.TataQrSourceType
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.HseHeroGradients
import com.example.ui.components.StatusPill
import com.example.ui.theme.SentinelColors
import com.example.ui.viewmodel.TataQrCodeViewModel
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.launch

@Composable
fun TataQrCodesTabContent(
    viewModel: TataQrCodeViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = SentinelColors.current
    val items by viewModel.items.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showAddOrEditDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<TataQrCodeItem?>(null) }
    var previewQrItem by remember { mutableStateOf<TataQrCodeItem?>(null) }
    var pendingDeleteItem by remember { mutableStateOf<TataQrCodeItem?>(null) }

    LaunchedEffect(message) {
        if (!message.isNullOrBlank()) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    val categories = remember(items) {
        val dynamic = items.mapNotNull { it.category.trim().takeIf { c -> c.isNotEmpty() } }.distinct()
        listOf("All") + (DEFAULT_TATA_QR_CATEGORIES + dynamic).distinct()
    }

    val filteredItems = remember(items, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        items.filter { item ->
            val catMatch = selectedCategory == "All" || item.category.equals(selectedCategory, ignoreCase = true)
            val queryMatch = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.category.lowercase().contains(q) ||
                item.url.lowercase().contains(q)
            catMatch && queryMatch
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tata_qr_codes_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Spotlight Header Banner with + Add QR Code button
        item(key = "tata_qr_header") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 3.dp,
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(HseHeroGradients.deepEmeraldHorizontal)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.QrCode2,
                                    contentDescription = "TATA QR CODES",
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "TATA QR CODES",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "${items.size} Forms synced · Tap any title to open directly in Chrome",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            editingItem = null
                            showAddOrEditDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = colors.emeraldHeader
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("add_tata_qr_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add QR Code", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Add QR Code (Scan · Image · Link)", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Search Bar
        item(key = "tata_qr_search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search TATA registers or links...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tata_qr_search_input")
            )
        }

        // Category Filter Chips
        item(key = "tata_qr_categories") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat, maxLines = 1) }
                    )
                }
            }
        }

        if (filteredItems.isEmpty()) {
            item(key = "tata_qr_empty") {
                EmptyModuleState(
                    icon = Icons.Filled.QrCode2,
                    title = if (items.isEmpty()) "Loading TATA QR CODES..." else "No matching registers",
                    subtitle = if (items.isEmpty()) {
                        "Your 16 TATA Microsoft Forms links are syncing to this workspace."
                    } else {
                        "Try another search term or tap Add QR Code above."
                    }
                )
            }
        } else {
            itemsIndexed(filteredItems, key = { _, it -> it.id }) { idx, item ->
                val serialLabel = (idx + 1).toString().padStart(2, '0')
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val opened = TataQrCodeHelper.openLinkInChrome(context, item.url)
                            if (!opened) {
                                Toast.makeText(context, "Could not open link in Chrome.", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .testTag("tata_qr_card_${item.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.emeraldSoft,
                                border = BorderStroke(1.dp, colors.emeraldHeader.copy(alpha = 0.25f)),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = serialLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = colors.emeraldHeader
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatusPill(
                                        label = item.category.ifBlank { "Forms" },
                                        containerColor = colors.emeraldSoft,
                                        contentColor = colors.emeraldHeader
                                    )
                                    StatusPill(
                                        label = "Open in Chrome",
                                        containerColor = colors.safetyOrangeSoft,
                                        contentColor = colors.safetyOrange
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Open in Chrome",
                                tint = colors.emeraldHeader,
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .size(20.dp)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.url,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { previewQrItem = item },
                                    modifier = Modifier.testTag("tata_qr_show_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.QrCode2,
                                        contentDescription = "Show QR Code",
                                        tint = colors.emeraldHeader
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        editingItem = item
                                        showAddOrEditDialog = true
                                    },
                                    modifier = Modifier.testTag("tata_qr_edit_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = "Edit QR Title or Link",
                                        tint = colors.emeraldHeader
                                    )
                                }
                                IconButton(
                                    onClick = { pendingDeleteItem = item },
                                    modifier = Modifier.testTag("tata_qr_delete_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "Delete QR Code",
                                        tint = colors.openRed
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }

    if (showAddOrEditDialog) {
        AddOrEditTataQrDialog(
            existing = editingItem,
            isBusy = isBusy,
            onDismiss = {
                showAddOrEditDialog = false
                editingItem = null
            },
            onSave = { title, url, category, sourceType, qrImageBase64 ->
                val target = editingItem
                if (target == null) {
                    viewModel.addQrCode(title, url, category, sourceType, qrImageBase64) {
                        showAddOrEditDialog = false
                    }
                } else {
                    viewModel.updateQrCode(target, title, url, category, sourceType, qrImageBase64) {
                        showAddOrEditDialog = false
                        editingItem = null
                    }
                }
            }
        )
    }

    previewQrItem?.let { item ->
        TataQrPreviewDialog(
            item = item,
            onOpenInChrome = {
                TataQrCodeHelper.openLinkInChrome(context, item.url)
            },
            onCopyLink = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText(item.title, item.url))
                Toast.makeText(context, "Link copied to clipboard.", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { previewQrItem = null }
        )
    }

    pendingDeleteItem?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            title = { Text("Remove QR Code?", fontWeight = FontWeight.Bold) },
            text = { Text("Remove \"${item.title}\" from TATA QR CODES for all site teammates?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteQrCode(item)
                        pendingDeleteItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.openRed)
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AddOrEditTataQrDialog(
    existing: TataQrCodeItem?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, url: String, category: String, sourceType: TataQrSourceType, qrImageBase64: String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val colors = SentinelColors.current

    var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var url by remember(existing?.id) { mutableStateOf(existing?.url.orEmpty()) }
    var category by remember(existing?.id) { mutableStateOf(existing?.category?.ifBlank { "Custom" } ?: "Custom") }
    var sourceType by remember(existing?.id) { mutableStateOf(existing?.sourceTypeEnum ?: TataQrSourceType.LINK) }
    var qrImageBase64 by remember(existing?.id) { mutableStateOf(existing?.qrImageBase64) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isDecoding by remember { mutableStateOf(false) }
    var helperHint by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(qrImageBase64) {
        previewBitmap = TataQrCodeHelper.decodeBase64Thumbnail(qrImageBase64)
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isDecoding = true
                helperHint = null
                val result = TataQrCodeHelper.decodeQrFromUri(context, uri)
                qrImageBase64 = result.thumbnailBase64
                sourceType = TataQrSourceType.QR_IMAGE
                if (!result.decodedText.isNullOrBlank()) {
                    url = result.decodedText.trim()
                    helperHint = "QR decoded automatically from image!"
                } else {
                    helperHint = "Image attached. No QR URL detected inside image—paste or edit the link below."
                }
                isDecoding = false
            }
        }
    }

    fun launchZeroPermissionScanner() {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()
        val scanner = GmsBarcodeScanning.getClient(context, options)
        scanner.startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue?.trim().orEmpty()
                if (raw.isNotEmpty()) {
                    url = raw
                    sourceType = TataQrSourceType.QR_SCAN
                    helperHint = "QR code scanned! Edit the title below and save."
                }
            }
            .addOnFailureListener {
                helperHint = "Live camera scanner unavailable on this device—use QR Image or paste Link instead."
            }
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = {
            Text(
                text = if (existing == null) "Add TATA QR Code" else "Edit TATA QR Code",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Add via QR Scan, QR Image, or Direct Link:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { launchZeroPermissionScanner() },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tata_qr_mode_scan")
                    ) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Scan QR", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = {
                            imagePickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tata_qr_mode_image")
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("QR Image", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = {
                            sourceType = TataQrSourceType.LINK
                            helperHint = "Paste or type the Microsoft Forms or web URL below."
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tata_qr_mode_link")
                    ) {
                        Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Link", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                    }
                }

                if (isDecoding) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Decoding QR image...", style = MaterialTheme.typography.bodySmall)
                    }
                }

                helperHint?.let { hint ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = colors.emeraldSoft,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.emeraldHeader,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                previewBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Uploaded QR code preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(110.dp)
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Register Title *") },
                    placeholder = { Text("e.g. Daily Scaffold Inspection") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tata_qr_title_input")
                )

                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Form / Target Link *") },
                    placeholder = { Text("https://forms.office.com/r/...") },
                    minLines = 2,
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tata_qr_url_input")
                )

                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DEFAULT_TATA_QR_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, url, category, sourceType, qrImageBase64) },
                enabled = !isBusy && !isDecoding && title.isNotBlank() && url.isNotBlank(),
                modifier = Modifier.testTag("tata_qr_save_button")
            ) {
                Text(if (existing == null) "Save QR Link" else "Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Cancel") }
        }
    )
}

@Composable
private fun TataQrPreviewDialog(
    item: TataQrCodeItem,
    onOpenInChrome: () -> Unit,
    onCopyLink: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SentinelColors.current
    var qrBitmap by remember(item.id, item.url, item.qrImageBase64) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(item.id, item.url, item.qrImageBase64) {
        qrBitmap = TataQrCodeHelper.decodeBase64Thumbnail(item.qrImageBase64)
            ?: TataQrCodeHelper.generateQrBitmap(item.url, 540)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier.size(220.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(12.dp)) {
                        val bmp = qrBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "QR Code for ${item.title}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            CircularProgressIndicator(modifier = Modifier.size(32.dp))
                        }
                    }
                }

                Text(
                    text = item.url,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onCopyLink,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy")
                    }
                    Button(
                        onClick = onOpenInChrome,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader),
                        modifier = Modifier.weight(1.4f)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Chrome")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
