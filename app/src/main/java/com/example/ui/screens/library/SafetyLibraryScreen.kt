package com.example.ui.screens.library

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.export.DocumentSaveHelper
import com.example.data.library.HandbookPage
import com.example.data.library.LibraryAttachmentType
import com.example.data.library.LibraryContentType
import com.example.data.library.LibraryLanguageMode
import com.example.data.library.LibraryOriginType
import com.example.data.library.PosterPaperSize
import com.example.data.library.SafetyHandbookData
import com.example.data.library.SafetyLibraryCategory
import com.example.data.library.SafetyLibraryDetails
import com.example.data.library.SafetyLibraryFilterState
import com.example.data.library.SafetyLibraryItem
import com.example.data.library.SafetyLibrarySearchEngine
import com.example.data.pdf.SafetyPosterPdfGenerator
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.StatusPill
import com.example.ui.theme.SentinelColors
import com.example.ui.viewmodel.SafetyLibraryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafetyLibraryScreen(
    viewModel: SafetyLibraryViewModel,
    isManager: Boolean,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val allItems by viewModel.allItems.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val colors = SentinelColors.current
    val context = LocalContext.current

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var languageMode by remember { mutableStateOf(LibraryLanguageMode.ENGLISH) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<SafetyLibraryCategory?>(null) }
    var showArchived by remember { mutableStateOf(false) }

    var activeDetailItem by remember { mutableStateOf<SafetyLibraryItem?>(null) }
    var editingItem by remember { mutableStateOf<SafetyLibraryItem?>(null) }
    var showCreateEditor by remember { mutableStateOf(false) }

    LaunchedEffect(message) {
        val msg = message
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    val tabs = listOf(
        "Posters & Guides",
        "Toolbox Talks",
        "Checklists",
        "Definitions",
        "30-Page Handbook"
    )

    val filteredItems = remember(allItems, selectedTab, searchQuery, selectedCategory, showArchived) {
        val base = SafetyLibrarySearchEngine.filter(
            allItems,
            SafetyLibraryFilterState(
                query = searchQuery,
                category = if (selectedTab == 0) selectedCategory else null,
                includeArchived = isManager && showArchived
            )
        )
        when (selectedTab) {
            0 -> base.filter {
                it.contentType == LibraryContentType.POSTER ||
                    it.contentType == LibraryContentType.INFOGRAPHIC ||
                    it.contentType == LibraryContentType.INSTRUCTION ||
                    it.contentType == LibraryContentType.DOCUMENT_PDF
            }
            1 -> base.filter { it.contentType == LibraryContentType.TBT }
            2 -> base.filter { it.contentType == LibraryContentType.CHECKLIST }
            3 -> base.filter { it.contentType == LibraryContentType.DEFINITION }
            else -> emptyList()
        }
    }

    val filteredHandbook = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) SafetyHandbookData.pages
        else SafetyHandbookData.pages.filter { p ->
            p.title.lowercase().contains(q) ||
                p.pageNumber.toString() == q ||
                p.bullets.any { it.lowercase().contains(q) }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (isManager && selectedTab != 4) {
                FloatingActionButton(
                    onClick = {
                        editingItem = null
                        showCreateEditor = true
                    },
                    containerColor = colors.emeraldHeader,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("library_add_entry_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Publish Safety Library Entry")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Language + Search Header
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (languageMode == LibraryLanguageMode.HINDI) "सुरक्षा जागरूकता लाइब्रेरी" else "Safety Awareness Library",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (languageMode == LibraryLanguageMode.HINDI) {
                                    "पोस्टर, 18 TBT, परिभाषाएँ और 30-पेज हैंडबुक"
                                } else {
                                    "Bilingual Posters, 18 TBTs, Definitions & 30-Page Handbook"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = colors.closedGreenSoft,
                            border = BorderStroke(1.dp, colors.emeraldHeader.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .clickable {
                                    languageMode = if (languageMode == LibraryLanguageMode.ENGLISH) {
                                        LibraryLanguageMode.HINDI
                                    } else {
                                        LibraryLanguageMode.ENGLISH
                                    }
                                }
                                .testTag("library_language_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Translate,
                                    contentDescription = "Switch Language",
                                    tint = colors.emeraldHeader,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (languageMode == LibraryLanguageMode.ENGLISH) "EN / हिंदी" else "हिंदी / EN",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.emeraldHeader
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                if (languageMode == LibraryLanguageMode.HINDI) "खतरे, LOTO, पीपीई, या पेज खोजें..."
                                else "Search hazards, LOTO, PPE, TBTs, definitions, or handbook..."
                            )
                        },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("library_search_field")
                    )

                    if (isManager && selectedTab != 4) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = showArchived,
                                onClick = { showArchived = !showArchived },
                                label = { Text(if (showArchived) "Showing Archived" else "Include Archived") }
                            )
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            }
                        }
                    }
                }
            }

            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 12.dp,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium) },
                        modifier = Modifier.testTag("library_tab_$index")
                    )
                }
            }

            // 20-Category Filter Row on Posters & Guides tab
            if (selectedTab == 0) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All 20 Categories") }
                        )
                    }
                    items(SafetyLibraryCategory.entries) { cat ->
                        val style = SafetyCategoryEmblems.styleFor(cat)
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            leadingIcon = {
                                Icon(
                                    imageVector = style.icon,
                                    contentDescription = null,
                                    tint = style.iconColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(if (languageMode == LibraryLanguageMode.HINDI) cat.titleHi else cat.shortLabel)
                            }
                        )
                    }
                }
            }

            // Content Feed
            if (selectedTab == 4) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = colors.closedGreenSoft),
                            border = BorderStroke(1.dp, colors.emeraldHeader.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = null,
                                    tint = colors.emeraldHeader,
                                    modifier = Modifier.size(30.dp)
                                )
                                Column {
                                    Text(
                                        text = "30-Page Site Safety Handbook",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.emeraldHeader
                                    )
                                    Text(
                                        text = "Quick field reference covering PPE, LOTO, Height, Rigging, Cleanroom, and Emergency Response.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    items(filteredHandbook, key = { it.pageNumber }) { page ->
                        HandbookPageCard(page)
                    }
                }
            } else if (filteredItems.isEmpty()) {
                EmptyModuleState(
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    title = "No matching library items",
                    subtitle = "Try clearing your search query or selecting another safety category."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredItems, key = { it.id }) { item ->
                        SafetyLibraryItemCard(
                            item = item,
                            languageMode = languageMode,
                            onClick = { activeDetailItem = item }
                        )
                    }
                }
            }
        }
    }

    activeDetailItem?.let { item ->
        SafetyLibraryDetailSheet(
            item = item,
            languageMode = languageMode,
            isManager = isManager,
            isBusy = isBusy,
            onDismiss = { activeDetailItem = null },
            onSwitchLanguage = {
                languageMode = if (languageMode == LibraryLanguageMode.ENGLISH) {
                    LibraryLanguageMode.HINDI
                } else {
                    LibraryLanguageMode.ENGLISH
                }
            },
            onGeneratePosterPdf = { paperSize, shouldPrint ->
                viewModel.generatePosterFile(item, languageMode, paperSize) { file ->
                    if (shouldPrint) {
                        SafetyPosterPdfGenerator.printPdfFile(context, file, item.titleEn)
                    } else {
                        DocumentSaveHelper.shareFile(
                            context,
                            file,
                            DocumentSaveHelper.MIME_PDF,
                            "Share ${item.titleEn}"
                        )
                    }
                }
            },
            onOpenAttachment = {
                viewModel.openAttachment(item) { file ->
                    val mime = item.attachmentMimeType.ifBlank { DocumentSaveHelper.MIME_PDF }
                    DocumentSaveHelper.openFile(context, file, mime)
                }
            },
            onEdit = {
                activeDetailItem = null
                editingItem = item
                showCreateEditor = true
            },
            onToggleArchive = {
                viewModel.toggleArchive(item)
                activeDetailItem = null
            }
        )
    }

    if (showCreateEditor && isManager) {
        SafetyLibraryAdminEditorDialog(
            existing = editingItem,
            isBusy = isBusy,
            onDismiss = {
                showCreateEditor = false
                editingItem = null
            },
            onSave = { cat, type, activity, titleEn, titleHi, descEn, descHi, msgEn, msgHi, details, attUri ->
                viewModel.saveItem(
                    existing = editingItem,
                    category = cat,
                    contentType = type,
                    workActivity = activity,
                    titleEn = titleEn,
                    titleHi = titleHi,
                    shortDescriptionEn = descEn,
                    shortDescriptionHi = descHi,
                    safetyMessageEn = msgEn,
                    safetyMessageHi = msgHi,
                    details = details,
                    attachmentUri = attUri,
                    onSaved = {
                        showCreateEditor = false
                        editingItem = null
                    }
                )
            }
        )
    }
}

@Composable
private fun SafetyLibraryItemCard(
    item: SafetyLibraryItem,
    languageMode: LibraryLanguageMode,
    onClick: () -> Unit
) {
    val colors = SentinelColors.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("library_card_${item.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            SafetyCategoryEmblemBadge(category = item.category, size = 46.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (languageMode == LibraryLanguageMode.HINDI) item.category.titleHi else item.category.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = SafetyCategoryEmblems.styleFor(item.category).iconColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (item.archived) {
                        StatusPill("ARCHIVED", colors.openRedSoft, colors.openRed)
                    } else if (item.originType == LibraryOriginType.ADMIN) {
                        StatusPill("SITE PUBLISHED", colors.closedGreenSoft, colors.closedGreen)
                    } else if (item.details.glossaryAbbreviation.isNotBlank()) {
                        StatusPill(item.details.glossaryAbbreviation, colors.closedGreenSoft, colors.emeraldHeader)
                    }
                }

                Text(
                    text = item.titleFor(languageMode),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = item.descriptionFor(languageMode),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (languageMode == LibraryLanguageMode.HINDI) item.contentType.labelHi else item.contentType.labelEn,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (item.workActivity.isNotBlank()) {
                        Text(
                            text = "• ${item.workActivity}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (item.attachmentType != LibraryAttachmentType.NONE) {
                        Icon(
                            Icons.Filled.AttachFile,
                            contentDescription = "Has attachment",
                            modifier = Modifier.size(14.dp),
                            tint = colors.emeraldHeader
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HandbookPageCard(page: HandbookPage) {
    val colors = SentinelColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusPill(
                    label = "PAGE ${page.pageNumber}",
                    containerColor = colors.closedGreenSoft,
                    contentColor = colors.emeraldHeader
                )
                Text(
                    text = page.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            page.bullets.forEach { bullet ->
                Text(
                    text = "• $bullet",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SafetyLibraryDetailSheet(
    item: SafetyLibraryItem,
    languageMode: LibraryLanguageMode,
    isManager: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSwitchLanguage: () -> Unit,
    onGeneratePosterPdf: (PosterPaperSize, Boolean) -> Unit,
    onOpenAttachment: () -> Unit,
    onEdit: () -> Unit,
    onToggleArchive: () -> Unit
) {
    val colors = SentinelColors.current
    var selectedPaperSize by remember { mutableStateOf(PosterPaperSize.A4) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SafetyCategoryEmblemBadge(category = item.category, size = 50.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (languageMode == LibraryLanguageMode.HINDI) item.category.titleHi else item.category.titleEn,
                        style = MaterialTheme.typography.labelMedium,
                        color = SafetyCategoryEmblems.styleFor(item.category).iconColor,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = item.titleFor(languageMode),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onSwitchLanguage) {
                    Icon(Icons.Filled.Translate, contentDescription = "Toggle EN/Hindi", tint = colors.emeraldHeader)
                }
            }

            // Key Safety Message Callout
            val safetyMsg = item.safetyMessageFor(languageMode)
            if (safetyMsg.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = colors.wipAmberSoft,
                    border = BorderStroke(1.dp, colors.wipAmber.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = safetyMsg,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.wipAmber,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            Text(
                text = item.descriptionFor(languageMode),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Glossary Definition Block
            if (item.details.glossaryAbbreviation.isNotBlank()) {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = colors.closedGreenSoft)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = item.details.glossaryAbbreviation,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.emeraldHeader
                        )
                        Text(
                            text = if (languageMode == LibraryLanguageMode.HINDI && item.details.glossaryFullFormHi.isNotBlank()) {
                                item.details.glossaryFullFormHi
                            } else {
                                item.details.glossaryFullFormEn
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // TBT Purpose
            val tbtPurpose = if (languageMode == LibraryLanguageMode.HINDI && item.details.tbtPurposeHi.isNotBlank()) {
                item.details.tbtPurposeHi
            } else item.details.tbtPurposeEn
            if (tbtPurpose.isNotBlank()) {
                LibraryBulletSection(
                    title = if (languageMode == LibraryLanguageMode.HINDI) "उद्देश्य (Purpose)" else "Toolbox Talk Purpose",
                    bullets = listOf(tbtPurpose),
                    accent = colors.emeraldHeader
                )
            }

            // Key Hazards
            val hazards = item.hazardsFor(languageMode)
            if (hazards.isNotEmpty()) {
                LibraryBulletSection(
                    title = if (languageMode == LibraryLanguageMode.HINDI) "मुख्य खतरे (Key Hazards)" else "Key Hazards",
                    bullets = hazards,
                    accent = colors.openRed
                )
            }

            // Controls / Checklist
            val controls = item.controlsFor(languageMode)
            if (controls.isNotEmpty()) {
                LibraryBulletSection(
                    title = if (languageMode == LibraryLanguageMode.HINDI) "सुरक्षा नियंत्रण (Preventive Controls)" else "Mandatory Preventive Controls",
                    bullets = controls,
                    accent = colors.closedGreen
                )
            }

            val checklist = item.checklistFor(languageMode)
            if (checklist.isNotEmpty()) {
                LibraryBulletSection(
                    title = if (languageMode == LibraryLanguageMode.HINDI) "जाँच सूची (Inspection Checklist)" else "Verification Checklist",
                    bullets = checklist,
                    accent = colors.emeraldHeader
                )
            }

            // Do's & Don'ts
            val dos = item.dosFor(languageMode)
            if (dos.isNotEmpty()) {
                LibraryBulletSection(
                    title = if (languageMode == LibraryLanguageMode.HINDI) "क्या करें (DO's)" else "DO's",
                    bullets = dos,
                    accent = colors.closedGreen
                )
            }
            val donts = item.dontsFor(languageMode)
            if (donts.isNotEmpty()) {
                LibraryBulletSection(
                    title = if (languageMode == LibraryLanguageMode.HINDI) "क्या न करें (DON'Ts)" else "DON'Ts",
                    bullets = donts,
                    accent = colors.openRed
                )
            }

            // TBT Discussion Questions
            val questions = if (languageMode == LibraryLanguageMode.HINDI && item.details.tbtQuestionsHi.isNotEmpty()) {
                item.details.tbtQuestionsHi
            } else item.details.tbtQuestionsEn
            if (questions.isNotEmpty()) {
                LibraryBulletSection(
                    title = if (languageMode == LibraryLanguageMode.HINDI) "चर्चा के प्रश्न (Discussion Questions)" else "Crew Discussion Questions",
                    bullets = questions,
                    accent = colors.wipAmber
                )
            }

            // Required PPE
            val ppe = item.ppeFor(languageMode)
            if (ppe.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (languageMode == LibraryLanguageMode.HINDI) "अनिवार्य पीपीई (Required PPE)" else "Required PPE",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ppe.forEach { gear ->
                            StatusPill(gear, colors.closedGreenSoft, colors.emeraldHeader)
                        }
                    }
                }
            }

            if (item.attachmentType != LibraryAttachmentType.NONE) {
                OutlinedButton(
                    onClick = onOpenAttachment,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.AttachFile, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Open Attached ${item.attachmentFileName.ifBlank { item.attachmentType.storageValue }}")
                }
            }

            HorizontalDivider()

            // Printable Poster PDF Section (A4 / A3)
            Text(
                text = "Printable Bilingual Safety Poster",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PosterPaperSize.entries.forEach { size ->
                    FilterChip(
                        selected = selectedPaperSize == size,
                        onClick = { selectedPaperSize = size },
                        label = { Text(size.label) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onGeneratePosterPdf(selectedPaperSize, false) },
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("library_share_poster_pdf"),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share PDF")
                }
                OutlinedButton(
                    onClick = { onGeneratePosterPdf(selectedPaperSize, true) },
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("library_print_poster_pdf")
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Print Poster")
                }
            }

            if (isManager) {
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onEdit,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit Entry")
                    }
                    OutlinedButton(
                        onClick = onToggleArchive,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            if (item.archived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (item.archived) "Restore" else "Archive")
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryBulletSection(
    title: String,
    bullets: List<String>,
    accent: Color
) {
    val colors = SentinelColors.current
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            bullets.forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier
                            .padding(top = 3.dp)
                            .size(14.dp)
                    )
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SafetyLibraryAdminEditorDialog(
    existing: SafetyLibraryItem?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        category: SafetyLibraryCategory,
        contentType: LibraryContentType,
        workActivity: String,
        titleEn: String,
        titleHi: String,
        shortDescriptionEn: String,
        shortDescriptionHi: String,
        safetyMessageEn: String,
        safetyMessageHi: String,
        details: SafetyLibraryDetails,
        attachmentUri: Uri?
    ) -> Unit
) {
    val colors = SentinelColors.current
    var category by remember { mutableStateOf(existing?.category ?: SafetyLibraryCategory.GENERAL_SAFETY) }
    var catExpanded by remember { mutableStateOf(false) }
    var contentType by remember { mutableStateOf(existing?.contentType ?: LibraryContentType.POSTER) }
    var typeExpanded by remember { mutableStateOf(false) }

    var workActivity by remember { mutableStateOf(existing?.workActivity ?: "General Site Work") }
    var titleEn by remember { mutableStateOf(existing?.titleEn ?: "") }
    var titleHi by remember { mutableStateOf(existing?.titleHi ?: "") }
    var descEn by remember { mutableStateOf(existing?.shortDescriptionEn ?: "") }
    var descHi by remember { mutableStateOf(existing?.shortDescriptionHi ?: "") }
    var msgEn by remember { mutableStateOf(existing?.safetyMessageEn ?: "") }
    var msgHi by remember { mutableStateOf(existing?.safetyMessageHi ?: "") }
    var hazardsText by remember { mutableStateOf(existing?.details?.hazardsEn?.joinToString("\n").orEmpty()) }
    var controlsText by remember { mutableStateOf(existing?.details?.preventiveControlsEn?.joinToString("\n").orEmpty()) }
    var ppeText by remember { mutableStateOf(existing?.details?.requiredPpeEn?.joinToString(", ").orEmpty()) }
    var attachmentUri by remember { mutableStateOf<Uri?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) attachmentUri = uri
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (existing == null) "Publish Safety Library Entry" else "Edit Safety Library Entry",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }

                ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = !catExpanded }) {
                    OutlinedTextField(
                        value = category.titleEn,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Safety Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        SafetyLibraryCategory.entries.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.titleEn) },
                                onClick = {
                                    category = c
                                    catExpanded = false
                                }
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(expanded = typeExpanded, onExpandedChange = { typeExpanded = !typeExpanded }) {
                    OutlinedTextField(
                        value = contentType.labelEn,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Content Type") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                        LibraryContentType.entries.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t.labelEn) },
                                onClick = {
                                    contentType = t
                                    typeExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = workActivity,
                    onValueChange = { workActivity = it },
                    label = { Text("Work Activity") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = titleEn,
                    onValueChange = { titleEn = it },
                    label = { Text("Title (English) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = titleHi,
                    onValueChange = { titleHi = it },
                    label = { Text("Title (हिंदी - Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = descEn,
                    onValueChange = { descEn = it },
                    label = { Text("Summary Description (English) *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = descHi,
                    onValueChange = { descHi = it },
                    label = { Text("Summary Description (हिंदी)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = msgEn,
                    onValueChange = { msgEn = it },
                    label = { Text("Key Safety Message / Slogan (EN)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = msgHi,
                    onValueChange = { msgHi = it },
                    label = { Text("Key Safety Message / Slogan (हिंदी)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hazardsText,
                    onValueChange = { hazardsText = it },
                    label = { Text("Key Hazards (one per line)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = controlsText,
                    onValueChange = { controlsText = it },
                    label = { Text("Preventive Controls (one per line)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ppeText,
                    onValueChange = { ppeText = it },
                    label = { Text("Required PPE (comma separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("application/pdf", "image/jpeg", "image/png")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (attachmentUri != null) "Attachment Selected (Ready to Upload)"
                        else "Attach Reference PDF or Poster Image (Optional)"
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val updatedDetails = (existing?.details ?: SafetyLibraryDetails()).copy(
                                hazardsEn = hazardsText.lines().map { it.trim() }.filter { it.isNotEmpty() },
                                preventiveControlsEn = controlsText.lines().map { it.trim() }.filter { it.isNotEmpty() },
                                requiredPpeEn = ppeText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                            )
                            onSave(
                                category,
                                contentType,
                                workActivity.trim().ifEmpty { "General Site Work" },
                                titleEn.trim(),
                                titleHi.trim(),
                                descEn.trim(),
                                descHi.trim(),
                                msgEn.trim(),
                                msgHi.trim(),
                                updatedDetails,
                                attachmentUri
                            )
                        },
                        enabled = !isBusy && titleEn.isNotBlank() && descEn.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldHeader)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text("Publish")
                        }
                    }
                }
            }
        }
    }
}
