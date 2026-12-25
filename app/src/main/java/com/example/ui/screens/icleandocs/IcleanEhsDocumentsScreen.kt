package com.example.ui.screens.icleandocs

import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.data.media.PhotoProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.icleandocs.IcleanDocCategory
import com.example.data.icleandocs.IcleanDocFileType
import com.example.data.icleandocs.IcleanDocTagCatalog
import com.example.data.icleandocs.IcleanDocumentValidator
import com.example.data.icleandocs.IcleanEhsCategory
import com.example.data.icleandocs.IcleanEhsDocument
import com.example.ui.components.AnimatedKpiCounter
import com.example.ui.components.HseHeroGradients
import com.example.ui.theme.SentinelColors
import com.example.ui.viewmodel.IcleanEhsDocumentsViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

private data class FileTypeVisual(
    val icon: ImageVector,
    val accent: Color,
    val softBg: Color
)

private fun IcleanDocFileType.visual(): FileTypeVisual = when (this) {
    IcleanDocFileType.PDF -> FileTypeVisual(
        icon = Icons.Filled.PictureAsPdf,
        accent = Color(0xFFDC2626),
        softBg = Color(0xFFFEE2E2)
    )
    IcleanDocFileType.EXCEL -> FileTypeVisual(
        icon = Icons.Filled.TableChart,
        accent = Color(0xFF0070D1),
        softBg = Color(0xFFDCFCE7)
    )
    IcleanDocFileType.IMAGE -> FileTypeVisual(
        icon = Icons.Filled.Image,
        accent = Color(0xFF7C3AED),
        softBg = Color(0xFFEDE9FE)
    )
    IcleanDocFileType.DOCX -> FileTypeVisual(
        icon = Icons.Filled.Description,
        accent = Color(0xFF2563EB),
        softBg = Color(0xFFDBEAFE)
    )
}

@Composable
fun IcleanEhsDocumentsScreen(
    viewModel: IcleanEhsDocumentsViewModel,
    canDeleteAsAdmin: Boolean,
    canUpload: Boolean = true,
    onDocumentShared: (title: String) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val colors = SentinelColors.current
    val documents by viewModel.documents.collectAsStateWithLifecycle()
    val customCategories by viewModel.categories.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var selectedFilter by remember { mutableStateOf<IcleanDocFileType?>(null) }
    var selectedCategoryFilter by remember { mutableStateOf<String?>(null) }
    var selectedTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var searchQuery by remember { mutableStateOf("") }
    var showUploadDialog by remember { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var pendingRenameCategory by remember { mutableStateOf<IcleanEhsCategory?>(null) }
    var pendingRenameDoc by remember { mutableStateOf<IcleanEhsDocument?>(null) }
    var pendingDeleteDoc by remember { mutableStateOf<IcleanEhsDocument?>(null) }
    var onCategoryAddedCallback by remember { mutableStateOf<((String) -> Unit)?>(null) }

    val pdfCount = remember(documents) { documents.count { it.fileTypeEnum == IcleanDocFileType.PDF } }
    val excelCount = remember(documents) { documents.count { it.fileTypeEnum == IcleanDocFileType.EXCEL } }
    val imageCount = remember(documents) { documents.count { it.fileTypeEnum == IcleanDocFileType.IMAGE } }
    val docxCount = remember(documents) { documents.count { it.fileTypeEnum == IcleanDocFileType.DOCX } }

    // Build workspace tag catalog: used tags sorted by frequency first, followed by remaining preset EHS tags
    val availableTagsWithCounts = remember(documents) {
        val countsByLower = LinkedHashMap<String, Pair<String, Int>>()
        documents.forEach { doc ->
            doc.tags.forEach { tag ->
                val key = tag.lowercase(Locale.US)
                val existing = countsByLower[key]
                if (existing == null) {
                    countsByLower[key] = tag to 1
                } else {
                    countsByLower[key] = existing.first to (existing.second + 1)
                }
            }
        }
        val usedSorted = countsByLower.values.sortedWith(
            compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first.lowercase(Locale.US) }
        )
        val remainingPresets = IcleanDocTagCatalog.presetTags
            .filter { preset -> !countsByLower.containsKey(preset.lowercase(Locale.US)) }
            .map { it to 0 }
        usedSorted + remainingPresets
    }

    val toggleTagFilter: (String) -> Unit = { tag ->
        val existingMatch = selectedTags.firstOrNull { it.equals(tag, ignoreCase = true) }
        selectedTags = if (existingMatch != null) {
            selectedTags - existingMatch
        } else {
            selectedTags + tag
        }
    }

    val clearAllFilters: () -> Unit = {
        searchQuery = ""
        selectedFilter = null
        selectedCategoryFilter = null
        selectedTags = emptySet()
    }

    val hasActiveFilters = searchQuery.isNotBlank() ||
        selectedFilter != null ||
        selectedCategoryFilter != null ||
        selectedTags.isNotEmpty()

    val filteredDocs = remember(documents, selectedFilter, selectedCategoryFilter, selectedTags, searchQuery) {
        val rawQ = searchQuery.trim().lowercase(Locale.US)
        val q = rawQ.removePrefix("#").trim()
        val catFilter = selectedCategoryFilter
        documents.filter { doc ->
            val matchesType = selectedFilter == null || doc.fileTypeEnum == selectedFilter
            val matchesCategory = catFilter == null ||
                doc.category.equals(catFilter, ignoreCase = true) ||
                doc.categoryDisplayLabel.equals(IcleanDocCategory.displayLabelFor(catFilter), ignoreCase = true)
            val matchesTags = selectedTags.isEmpty() || selectedTags.all { wanted ->
                doc.tags.any { it.equals(wanted, ignoreCase = true) }
            }
            val matchesQuery = q.isEmpty() ||
                doc.title.lowercase(Locale.US).contains(q) ||
                doc.fileName.lowercase(Locale.US).contains(q) ||
                doc.uploadedByName.lowercase(Locale.US).contains(q) ||
                doc.categoryDisplayLabel.lowercase(Locale.US).contains(q) ||
                doc.fileTypeEnum.displayLabel.lowercase(Locale.US).contains(q) ||
                doc.fileTypeEnum.shortBadge.lowercase(Locale.US).contains(q) ||
                doc.fileExtension.lowercase(Locale.US).contains(q) ||
                doc.notes.lowercase(Locale.US).contains(q) ||
                doc.tags.any { it.lowercase(Locale.US).contains(q) }
            matchesType && matchesCategory && matchesTags && matchesQuery
        }
    }

    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.US) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (canUpload) {
                ExtendedFloatingActionButton(
                    onClick = { showUploadDialog = true },
                    icon = { Icon(Icons.Filled.CloudUpload, contentDescription = null) },
                    text = { Text(stringResource(R.string.iclean_docs_share_cta), fontWeight = FontWeight.Bold) },
                    containerColor = Color(0xFF032340),
                    contentColor = Color.White,
                    modifier = Modifier.testTag("iclean_docs_upload_fab")
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("iclean_docs_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Deep Emerald Gradient Hero Header
            item(key = "iclean_docs_hero") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 0.dp,
                    border = BorderStroke(1.dp, Color(0xFF0070D1).copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(HseHeroGradients.deepEmeraldHorizontal)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.FolderShared,
                                        contentDescription = stringResource(R.string.iclean_docs_title),
                                        tint = Color(0xFFFBBF24),
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.iclean_docs_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.iclean_docs_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFE6F2FC)
                                )
                            }
                        }

                        // Live Animated Counter Strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HeroDocStatPill(
                                label = "Shared",
                                count = documents.size,
                                accentColor = Color(0xFFFBBF24),
                                modifier = Modifier.weight(1f)
                            )
                            HeroDocStatPill(
                                label = "PDF",
                                count = pdfCount,
                                accentColor = Color(0xFFFCA5A5),
                                modifier = Modifier.weight(1f)
                            )
                            HeroDocStatPill(
                                label = "Excel",
                                count = excelCount,
                                accentColor = Color(0xFF7ED900),
                                modifier = Modifier.weight(1f)
                            )
                            HeroDocStatPill(
                                label = "Img/Doc",
                                count = imageCount + docxCount,
                                accentColor = Color(0xFFC4B5FD),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (canDeleteAsAdmin) {
                                    "PDF · Excel · Images · DOCX only  •  Live across all logged-in teammates  •  Admin delete enabled"
                                } else {
                                    "PDF · Excel · Images · DOCX only  •  All teammates can share & view live  •  Admin-protected delete"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.92f),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // 2. Upload progress / feedback banners
            item(key = "iclean_docs_feedback") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnimatedVisibility(
                        visible = uiState.isUploading,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFE6F2FC),
                            border = BorderStroke(1.dp, Color(0xFF0070D1).copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = uiState.uploadProgressText ?: "Uploading document to team workspace…",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF032340)
                                )
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = Color(0xFF0070D1)
                                )
                            }
                        }
                    }

                    uiState.errorMessage?.let { err ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.openRedSoft,
                            border = BorderStroke(1.dp, colors.openRed.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.openRed,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { viewModel.clearMessages() }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Dismiss error", tint = colors.openRed)
                                }
                            }
                        }
                    }

                    uiState.statusMessage?.let { msg ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.closedGreenSoft,
                            border = BorderStroke(1.dp, colors.closedGreen.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.closedGreen,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { viewModel.clearMessages() }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Dismiss message", tint = colors.closedGreen)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Search & Format Filter Chips (All, PDF, Excel, Images, DOCX)
            item(key = "iclean_docs_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        placeholder = { Text("Quick search title, filename, #tags, PDF, Excel…") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Quick search documents") },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("iclean_docs_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedFilter == null,
                            onClick = { selectedFilter = null },
                            label = { Text("All (${documents.size})", fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("iclean_filter_all")
                        )
                        IcleanDocFileType.entries.forEach { ft ->
                            val vis = ft.visual()
                            val count = when (ft) {
                                IcleanDocFileType.PDF -> pdfCount
                                IcleanDocFileType.EXCEL -> excelCount
                                IcleanDocFileType.IMAGE -> imageCount
                                IcleanDocFileType.DOCX -> docxCount
                            }
                            FilterChip(
                                selected = selectedFilter == ft,
                                onClick = { selectedFilter = if (selectedFilter == ft) null else ft },
                                leadingIcon = {
                                    Icon(
                                        imageVector = vis.icon,
                                        contentDescription = null,
                                        tint = if (selectedFilter == ft) Color.White else vis.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("${ft.displayLabel} ($count)", fontWeight = FontWeight.SemiBold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = vis.accent,
                                    selectedLabelColor = Color.White,
                                    selectedLeadingIconColor = Color.White
                                ),
                                modifier = Modifier.testTag("iclean_filter_${ft.name.lowercase()}")
                            )
                        }
                    }

                    // Category Filter Strip + "+ Category" Action
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (canUpload) {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    onCategoryAddedCallback = null
                                    showAddCategoryDialog = true
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = "Add category",
                                        tint = Color(0xFF032340),
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = "+ Category",
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF032340)
                                    )
                                },
                                border = BorderStroke(1.dp, Color(0xFF0070D1).copy(alpha = 0.55f)),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color(0xFFE6F2FC)
                                ),
                                modifier = Modifier.testTag("iclean_add_category_chip")
                            )
                        }

                        FilterChip(
                            selected = selectedCategoryFilter == null,
                            onClick = { selectedCategoryFilter = null },
                            label = { Text("All Categories", style = MaterialTheme.typography.labelSmall) }
                        )

                        customCategories.forEach { customCat ->
                            val isSelected = selectedCategoryFilter?.equals(customCat.name, ignoreCase = true) == true
                            val canRenameCat = canDeleteAsAdmin || customCat.userId == viewModel.currentUserId
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedCategoryFilter = if (isSelected) null else customCat.name
                                },
                                label = {
                                    Text(
                                        text = customCat.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                trailingIcon = if (canRenameCat) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Rename ${customCat.name}",
                                            modifier = Modifier
                                                .size(15.dp)
                                                .clickable { pendingRenameCategory = customCat }
                                                .testTag("iclean_rename_cat_${customCat.id}")
                                        )
                                    }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF032340),
                                    selectedLabelColor = Color.White,
                                    selectedTrailingIconColor = Color.White
                                ),
                                modifier = Modifier.testTag("iclean_custom_cat_${customCat.id}")
                            )
                        }

                        IcleanDocCategory.entries.forEach { cat ->
                            val isSelected = selectedCategoryFilter?.equals(cat.storageValue, ignoreCase = true) == true
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedCategoryFilter = if (isSelected) null else cat.storageValue
                                },
                                label = {
                                    Text(
                                        text = cat.displayLabel,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }

                    // Multi-Select Tag Filter Bar
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Tag,
                                    contentDescription = "Filter by tags",
                                    tint = Color(0xFF032340),
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (selectedTags.isEmpty()) {
                                        "Filter by Tags (multi-select)"
                                    } else {
                                        "Tags (${selectedTags.size} selected)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF032340)
                                )
                            }
                            if (selectedTags.isNotEmpty()) {
                                TextButton(
                                    onClick = { selectedTags = emptySet() },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier.testTag("iclean_clear_tags_btn")
                                ) {
                                    Text("Clear Tags", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            availableTagsWithCounts.forEach { (tag, count) ->
                                val isTagSelected = selectedTags.any { it.equals(tag, ignoreCase = true) }
                                FilterChip(
                                    selected = isTagSelected,
                                    onClick = { toggleTagFilter(tag) },
                                    label = {
                                        Text(
                                            text = if (count > 0) "#$tag ($count)" else "#$tag",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isTagSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFF032340),
                                        selectedLabelColor = Color.White,
                                        containerColor = if (count > 0) Color(0xFFF0FDF4) else MaterialTheme.colorScheme.surface
                                    ),
                                    modifier = Modifier.testTag("iclean_tag_filter_${tag.lowercase(Locale.US).replace(" ", "_")}")
                                )
                            }
                        }
                    }

                    // Live Active Filter Summary Banner
                    AnimatedVisibility(
                        visible = hasActiveFilters,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFE6F2FC),
                            border = BorderStroke(1.dp, Color(0xFF0070D1).copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Showing ${filteredDocs.size} of ${documents.size} documents",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF032340)
                                )
                                TextButton(
                                    onClick = clearAllFilters,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("iclean_clear_all_filters_btn")
                                ) {
                                    Text(
                                        text = "Clear Filters",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF032340)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Empty state or live team document cards
            if (filteredDocs.isEmpty()) {
                item(key = "iclean_docs_empty") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 34.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFE6F2FC),
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.UploadFile,
                                        contentDescription = null,
                                        tint = Color(0xFF0070D1),
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (documents.isEmpty()) {
                                    "No Team Documents Shared Yet"
                                } else {
                                    "No Matching Documents Found"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (documents.isEmpty()) {
                                    "Share PDFs, Excel registers, site images, or Word (.docx) files here so every logged-in teammate can access them instantly."
                                } else {
                                    "Try clearing your quick search, tag selection, or format/category filters."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (documents.isEmpty() && canUpload) {
                                Spacer(Modifier.height(4.dp))
                                Button(
                                    onClick = { showUploadDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF032340)),
                                    modifier = Modifier.testTag("iclean_docs_empty_upload_btn")
                                ) {
                                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Share First Document")
                                }
                            } else if (hasActiveFilters) {
                                Spacer(Modifier.height(4.dp))
                                OutlinedButton(
                                    onClick = clearAllFilters,
                                    modifier = Modifier.testTag("iclean_empty_clear_filters_btn")
                                ) {
                                    Text("Clear All Filters", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            } else {
                items(
                    items = filteredDocs,
                    key = { it.id }
                ) { doc ->
                    val canRenameDoc = canDeleteAsAdmin || doc.userId == viewModel.currentUserId
                    IcleanDocumentCard(
                        doc = doc,
                        isBusy = uiState.busyDocId == doc.id,
                        formattedTime = doc.updatedAt?.toDate()?.let { dateFormatter.format(it) }
                            ?: doc.createdAt?.toDate()?.let { dateFormatter.format(it) }
                            ?: "Just now",
                        selectedTags = selectedTags,
                        canRename = canRenameDoc,
                        canDeleteAsAdmin = canDeleteAsAdmin,
                        onTagClick = toggleTagFilter,
                        onOpen = { viewModel.openDocument(context, doc) },
                        onShare = { viewModel.shareDocument(context, doc) },
                        onRequestRename = { pendingRenameDoc = doc },
                        onRequestDelete = { pendingDeleteDoc = doc }
                    )
                }
            }
        }
    }

    if (showUploadDialog) {
        IcleanDocumentUploadDialog(
            isUploading = uiState.isUploading,
            customCategories = customCategories,
            onRequestAddCategory = { onCreated ->
                onCategoryAddedCallback = onCreated
                showAddCategoryDialog = true
            },
            onDismiss = { if (!uiState.isUploading) showUploadDialog = false },
            onUpload = { uri, title, category, notes, tags ->
                viewModel.uploadFile(
                    uri = uri,
                    title = title,
                    category = category,
                    notes = notes,
                    tags = tags,
                    onSuccess = { sharedTitle ->
                        showUploadDialog = false
                        onDocumentShared(sharedTitle)
                    }
                )
            }
        )
    }

    if (showAddCategoryDialog) {
        AddOrRenameCategoryDialog(
            title = "Add Document Category",
            confirmLabel = "Add Category",
            initialName = "",
            isBusy = uiState.isSavingMeta,
            showDelete = false,
            onDismiss = {
                if (!uiState.isSavingMeta) {
                    showAddCategoryDialog = false
                    onCategoryAddedCallback = null
                }
            },
            onConfirm = { name ->
                viewModel.createCustomCategory(name) { createdName ->
                    onCategoryAddedCallback?.invoke(createdName)
                    onCategoryAddedCallback = null
                    showAddCategoryDialog = false
                }
            },
            onDelete = {}
        )
    }

    pendingRenameCategory?.let { cat ->
        AddOrRenameCategoryDialog(
            title = "Rename Category",
            confirmLabel = "Save Name",
            initialName = cat.name,
            isBusy = uiState.isSavingMeta,
            showDelete = canDeleteAsAdmin,
            onDismiss = { if (!uiState.isSavingMeta) pendingRenameCategory = null },
            onConfirm = { newName ->
                viewModel.renameCustomCategory(cat, newName) { renamed ->
                    if (selectedCategoryFilter?.equals(cat.name, ignoreCase = true) == true) {
                        selectedCategoryFilter = renamed
                    }
                    pendingRenameCategory = null
                }
            },
            onDelete = {
                viewModel.deleteCustomCategory(cat)
                if (selectedCategoryFilter?.equals(cat.name, ignoreCase = true) == true) {
                    selectedCategoryFilter = null
                }
                pendingRenameCategory = null
            }
        )
    }

    pendingRenameDoc?.let { doc ->
        IcleanDocumentRenameDialog(
            doc = doc,
            customCategories = customCategories,
            isBusy = uiState.isSavingMeta,
            onRequestAddCategory = { onCreated ->
                onCategoryAddedCallback = onCreated
                showAddCategoryDialog = true
            },
            onDismiss = { if (!uiState.isSavingMeta) pendingRenameDoc = null },
            onSave = { newTitle, newCategory, newNotes, newTags ->
                viewModel.renameDocument(
                    doc = doc,
                    newTitle = newTitle,
                    newCategory = newCategory,
                    newNotes = newNotes,
                    newTags = newTags,
                    onSuccess = { pendingRenameDoc = null }
                )
            }
        )
    }

    uiState.previewImageFile?.let { imgFile ->
        uiState.previewImageDoc?.let { imgDoc ->
            IcleanImagePreviewDialog(
                file = imgFile,
                doc = imgDoc,
                onShare = { viewModel.shareDocument(context, imgDoc) },
                onDismiss = { viewModel.dismissImagePreview() }
            )
        }
    }

    pendingDeleteDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { pendingDeleteDoc = null },
            title = { Text("Delete Team Document?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Remove \"${doc.title}\" (${doc.fileName}) from ICLEAN EHS DOCUMENTS? It will be removed for all teammates in this workspace."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteDocument(doc)
                        pendingDeleteDoc = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.openRed),
                    modifier = Modifier.testTag("iclean_doc_confirm_delete_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteDoc = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun HeroDocStatPill(
    label: String,
    count: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedKpiCounter(
                targetValue = count,
                style = MaterialTheme.typography.titleMedium,
                color = accentColor,
                formatWithCommas = false
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IcleanDocumentCard(
    doc: IcleanEhsDocument,
    isBusy: Boolean,
    formattedTime: String,
    selectedTags: Set<String>,
    canRename: Boolean,
    canDeleteAsAdmin: Boolean,
    onTagClick: (String) -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onRequestRename: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val colors = SentinelColors.current
    val vis = doc.fileTypeEnum.visual()

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, vis.accent.copy(alpha = 0.24f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isBusy, onClick = onOpen)
            .testTag("iclean_doc_card_${doc.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = vis.softBg,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = vis.icon,
                            contentDescription = doc.fileTypeEnum.displayLabel,
                            tint = vis.accent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = vis.accent
                        ) {
                            Text(
                                text = doc.fileTypeEnum.shortBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = doc.categoryDisplayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = "${doc.fileName}  •  ${doc.formattedSize}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = "Shared by ${doc.uploadedByName.ifBlank { "Teammate" }}  •  $formattedTime",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.emeraldHeader,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (doc.notes.isNotBlank()) {
                Text(
                    text = doc.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (doc.tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    doc.tags.forEach { tag ->
                        val active = selectedTags.any { it.equals(tag, ignoreCase = true) }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) Color(0xFF032340) else Color(0xFFE6F2FC),
                            border = BorderStroke(
                                1.dp,
                                if (active) Color(0xFF032340) else Color(0xFF0070D1).copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { onTagClick(tag) }
                                .testTag("iclean_card_tag_${doc.id}_${tag.lowercase(Locale.US).replace(" ", "_")}")
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) Color.White else Color(0xFF032340),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onOpen,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = vis.accent,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("iclean_doc_open_${doc.id}")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (doc.fileTypeEnum == IcleanDocFileType.IMAGE) "Preview" else "Open",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                OutlinedButton(
                    onClick = onShare,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("iclean_doc_share_${doc.id}")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = "Share document", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Share", fontWeight = FontWeight.SemiBold)
                }

                if (canRename) {
                    IconButton(
                        onClick = onRequestRename,
                        enabled = !isBusy,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("iclean_doc_rename_${doc.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Rename document",
                            tint = colors.emeraldHeader
                        )
                    }
                }

                if (canDeleteAsAdmin) {
                    IconButton(
                        onClick = onRequestDelete,
                        enabled = !isBusy,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("iclean_doc_delete_${doc.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Delete document (Admin)",
                            tint = colors.openRed
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IcleanDocumentUploadDialog(
    isUploading: Boolean,
    customCategories: List<IcleanEhsCategory>,
    onRequestAddCategory: (onCreated: (String) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onUpload: (uri: Uri, title: String, category: String, notes: String, tags: List<String>) -> Unit
) {
    val context = LocalContext.current
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var pickedFileName by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(IcleanDocCategory.SOP_POLICY.storageValue) }
    var selectedTags by remember { mutableStateOf<List<String>>(emptyList()) }
    var localError by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pickedUri = uri
            val resolvedName = context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Selected Document"

            pickedFileName = resolvedName
            if (title.isBlank()) {
                title = resolvedName.substringBeforeLast('.', resolvedName).take(120)
            }
            localError = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Share to ICLEAN EHS DOCUMENTS",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Allowed formats ONLY: PDF, Excel (.xls/.xlsx), Images (.jpg/.png/.webp), and Word (.docx) up to 8 MB. Visible live to all logged-in teammates.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = { filePicker.launch(IcleanDocumentValidator.SUPPORTED_PICKER_MIMES) },
                    enabled = !isUploading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("iclean_upload_pick_file_button")
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = pickedFileName ?: "Select PDF / Excel / Image / DOCX",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(200) },
                    label = { Text("Document Title *") },
                    singleLine = true,
                    enabled = !isUploading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("iclean_upload_title_input")
                )

                CategorySelectorSection(
                    selectedCategory = selectedCategory,
                    customCategories = customCategories,
                    enabled = !isUploading,
                    onSelectCategory = { selectedCategory = it },
                    onAddCategoryClick = {
                        onRequestAddCategory { newCatName ->
                            selectedCategory = newCatName
                        }
                    }
                )

                TagSelectorSection(
                    selectedTags = selectedTags,
                    enabled = !isUploading,
                    onTagsChanged = { selectedTags = it }
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(600) },
                    label = { Text("Team Notes (Optional)") },
                    minLines = 2,
                    maxLines = 3,
                    enabled = !isUploading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("iclean_upload_notes_input")
                )

                localError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val uri = pickedUri
                    if (uri == null) {
                        localError = "Please select a PDF, Excel, Image, or DOCX file first."
                        return@Button
                    }
                    if (title.trim().isEmpty()) {
                        localError = "Please enter a document title."
                        return@Button
                    }
                    onUpload(uri, title.trim(), selectedCategory, notes.trim(), selectedTags)
                },
                enabled = !isUploading,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF032340)),
                modifier = Modifier.testTag("iclean_upload_submit_button")
            ) {
                if (isUploading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Share with Team", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isUploading) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategorySelectorSection(
    selectedCategory: String,
    customCategories: List<IcleanEhsCategory>,
    enabled: Boolean,
    onSelectCategory: (String) -> Unit,
    onAddCategoryClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Category",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
            TextButton(
                onClick = onAddCategoryClick,
                enabled = enabled,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.testTag("iclean_dialog_add_category_btn")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(3.dp))
                Text("+ Category", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IcleanDocCategory.entries.forEach { cat ->
                val isSelected = selectedCategory.equals(cat.storageValue, ignoreCase = true)
                FilterChip(
                    selected = isSelected,
                    onClick = { if (enabled) onSelectCategory(cat.storageValue) },
                    label = { Text(cat.displayLabel, style = MaterialTheme.typography.labelSmall) }
                )
            }
            customCategories.forEach { customCat ->
                val isSelected = selectedCategory.equals(customCat.name, ignoreCase = true)
                FilterChip(
                    selected = isSelected,
                    onClick = { if (enabled) onSelectCategory(customCat.name) },
                    label = { Text(customCat.name, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFF032340),
                        selectedLabelColor = Color.White
                    )
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagSelectorSection(
    selectedTags: List<String>,
    enabled: Boolean,
    onTagsChanged: (List<String>) -> Unit
) {
    var customTagInput by remember { mutableStateOf("") }
    val maxTags = IcleanDocTagCatalog.MAX_TAGS_PER_DOCUMENT

    fun addTag(raw: String) {
        val clean = IcleanDocTagCatalog.normalizeSingleTag(raw) ?: return
        if (selectedTags.size >= maxTags) return
        if (selectedTags.any { it.equals(clean, ignoreCase = true) }) return
        onTagsChanged(selectedTags + clean)
    }

    fun toggleTag(tag: String) {
        val existing = selectedTags.firstOrNull { it.equals(tag, ignoreCase = true) }
        if (existing != null) {
            onTagsChanged(selectedTags.filterNot { it.equals(tag, ignoreCase = true) })
        } else if (selectedTags.size < maxTags) {
            onTagsChanged(selectedTags + tag)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tags (Preset + Custom)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${selectedTags.size}/$maxTags",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Custom tags added that aren't in presets show as removable chips
        val customOnly = selectedTags.filter { sel ->
            IcleanDocTagCatalog.presetTags.none { it.equals(sel, ignoreCase = true) }
        }
        if (customOnly.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                customOnly.forEach { tag ->
                    FilterChip(
                        selected = true,
                        onClick = { if (enabled) toggleTag(tag) },
                        label = { Text("#$tag", style = MaterialTheme.typography.labelSmall) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Remove $tag",
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF032340),
                            selectedLabelColor = Color.White,
                            selectedTrailingIconColor = Color.White
                        )
                    )
                }
            }
        }

        // Add Custom Tag Input Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = customTagInput,
                onValueChange = { customTagInput = it.take(IcleanDocTagCatalog.MAX_TAG_LENGTH) },
                placeholder = { Text("Add custom tag (e.g. Phase-2, Bay-4)") },
                singleLine = true,
                enabled = enabled && selectedTags.size < maxTags,
                modifier = Modifier
                    .weight(1f)
                    .testTag("iclean_custom_tag_input")
            )
            OutlinedButton(
                onClick = {
                    addTag(customTagInput)
                    customTagInput = ""
                },
                enabled = enabled && selectedTags.size < maxTags && customTagInput.trim().isNotEmpty(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("iclean_add_custom_tag_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add custom tag", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(2.dp))
                Text("Tag", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }

        // Preset EHS Tag Chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IcleanDocTagCatalog.presetTags.forEach { preset ->
                val isSelected = selectedTags.any { it.equals(preset, ignoreCase = true) }
                FilterChip(
                    selected = isSelected,
                    onClick = { if (enabled) toggleTag(preset) },
                    label = { Text("#$preset", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFF032340),
                        selectedLabelColor = Color.White
                    )
                )
            }
        }
    }
}

@Composable
private fun IcleanDocumentRenameDialog(
    doc: IcleanEhsDocument,
    customCategories: List<IcleanEhsCategory>,
    isBusy: Boolean,
    onRequestAddCategory: (onCreated: (String) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (newTitle: String, newCategory: String, newNotes: String, newTags: List<String>) -> Unit
) {
    var title by remember(doc.id) { mutableStateOf(doc.title) }
    var selectedCategory by remember(doc.id) { mutableStateOf(doc.category) }
    var notes by remember(doc.id) { mutableStateOf(doc.notes) }
    var selectedTags by remember(doc.id) { mutableStateOf(doc.tags) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Rename & Edit Document",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "File: ${doc.fileName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(200) },
                    label = { Text("Document Title *") },
                    singleLine = true,
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("iclean_rename_doc_title_input")
                )
                CategorySelectorSection(
                    selectedCategory = selectedCategory,
                    customCategories = customCategories,
                    enabled = !isBusy,
                    onSelectCategory = { selectedCategory = it },
                    onAddCategoryClick = {
                        onRequestAddCategory { newCat -> selectedCategory = newCat }
                    }
                )
                TagSelectorSection(
                    selectedTags = selectedTags,
                    enabled = !isBusy,
                    onTagsChanged = { selectedTags = it }
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(600) },
                    label = { Text("Team Notes (Optional)") },
                    minLines = 2,
                    maxLines = 3,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth()
                )
                localError?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().isEmpty()) {
                        localError = "Document title cannot be empty."
                        return@Button
                    }
                    onSave(title.trim(), selectedCategory, notes.trim(), selectedTags)
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF032340)),
                modifier = Modifier.testTag("iclean_rename_doc_save_button")
            ) {
                Text("Save Changes", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun AddOrRenameCategoryDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    isBusy: Boolean,
    showDelete: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    onDelete: () -> Unit
) {
    val colors = SentinelColors.current
    var name by remember(initialName) { mutableStateOf(initialName) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Category Name *") },
                    placeholder = { Text("e.g., Cleanroom Permits, Crane TPI") },
                    singleLine = true,
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("iclean_category_name_input")
                )
                localError?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if (showDelete) {
                    TextButton(
                        onClick = onDelete,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("iclean_delete_category_button")
                    ) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = null,
                            tint = colors.openRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Delete Category (Admin)", color = colors.openRed)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        localError = "Please enter a category name."
                        return@Button
                    }
                    onConfirm(name.trim())
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF032340)),
                modifier = Modifier.testTag("iclean_category_confirm_button")
            ) {
                Text(confirmLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun IcleanImagePreviewDialog(
    file: File,
    doc: IcleanEhsDocument,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val decodeState by produceState<Pair<Boolean, Bitmap?>>(
        initialValue = false to null,
        key1 = file.absolutePath
    ) {
        value = true to withContext(Dispatchers.IO) {
            PhotoProcessor.decodeFileSampled(file.absolutePath, maxDimension = 1600)
        }
    }
    val isDecoded = decodeState.first
    val bitmap = decodeState.second

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF0B131E)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(HseHeroGradients.deepEmeraldHorizontal)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = doc.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${doc.fileName} · ${doc.formattedSize}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFE6F2FC),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onShare) {
                        Icon(Icons.Filled.Share, contentDescription = "Share image", tint = Color.White)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close preview", tint = Color.White)
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        !isDecoded -> {
                            CircularProgressIndicator(color = Color(0xFF7ED900))
                        }
                        bitmap != null -> {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = doc.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        else -> {
                            Text(
                                text = "Unable to decode preview image. Tap Share to open in your Gallery app.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}
