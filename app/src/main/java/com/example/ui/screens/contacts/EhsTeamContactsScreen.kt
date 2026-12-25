package com.example.ui.screens.contacts

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.workspace.MemberStatus
import com.example.data.workspace.WorkspaceContext
import com.example.data.workspace.WorkspaceMember
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.StatusPill
import com.example.ui.components.UserAvatar
import com.example.ui.theme.SentinelColors
import java.net.URLEncoder

private val WhatsAppGreen = Color(0xFF16A34A)
private val WhatsAppGreenSoft = Color(0xFFDCFCE7)

private data class WhatsAppSafetyTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val buildMessage: (teammateName: String, siteName: String) -> String
)

private val SafetyWhatsAppTemplates = listOf(
    WhatsAppSafetyTemplate(
        id = "direct_chat",
        title = "Direct WhatsApp Chat",
        subtitle = "Open a quick message with your teammate",
        buildMessage = { name, site ->
            "Hi $name, connecting from SENTRIX ($site)."
        }
    ),
    WhatsAppSafetyTemplate(
        id = "urgent_hazard",
        title = "Urgent Hazard Alert",
        subtitle = "Flag an unsafe act or condition needing immediate action",
        buildMessage = { name, site ->
            "Hi $name, URGENT EHS HAZARD ALERT at $site. Please check SENTRIX immediately and confirm corrective action."
        }
    ),
    WhatsAppSafetyTemplate(
        id = "permit_check",
        title = "Permit / PTW Verification",
        subtitle = "Follow up on Work Permit approval or expiry",
        buildMessage = { name, site ->
            "Hi $name, please review the active Permit to Work (PTW) status at $site in SENTRIX."
        }
    ),
    WhatsAppSafetyTemplate(
        id = "toolbox_talk",
        title = "Toolbox Talk & PPE Briefing",
        subtitle = "Coordinate daily shift briefing and PPE readiness",
        buildMessage = { name, site ->
            "Hi $name, reminder for today's Toolbox Talk & PPE check at $site. Please update attendance in SENTRIX."
        }
    ),
    WhatsAppSafetyTemplate(
        id = "doc_shared",
        title = "ICLEAN EHS Document Shared",
        subtitle = "Notify teammate about a new SOP, Excel, or PDF upload",
        buildMessage = { name, site ->
            "Hi $name, a new safety document has been shared in ICLEAN EHS DOCUMENTS for $site. Please review it on SENTRIX."
        }
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EhsTeamContactsScreen(
    workspaceContext: WorkspaceContext,
    onEditMyDetails: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val colors = SentinelColors.current
    val currentUid = workspaceContext.currentMember.effectiveUid
    val siteName = workspaceContext.workspace.siteName.ifBlank { workspaceContext.workspace.companyName }

    var searchQuery by remember { mutableStateOf("") }
    var selectedDepartment by remember { mutableStateOf<String?>(null) }
    var whatsappTarget by remember { mutableStateOf<WorkspaceMember?>(null) }

    val approvedMembers = remember(workspaceContext.teamMembers, currentUid) {
        workspaceContext.teamMembers
            .filter { it.statusEnum == MemberStatus.APPROVED }
            .sortedWith(
                compareByDescending<WorkspaceMember> { it.effectiveUid == currentUid }
                    .thenByDescending { it.phoneNumber.isNotBlank() }
                    .thenBy { it.displayName.lowercase() }
            )
    }

    val departments = remember(approvedMembers) {
        approvedMembers
            .map { it.department.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }

    val reachableCount = remember(approvedMembers) {
        approvedMembers.count { normalizeWhatsAppDigits(it.phoneNumber) != null }
    }

    val filteredMembers = remember(approvedMembers, searchQuery, selectedDepartment) {
        val q = searchQuery.trim().lowercase()
        approvedMembers.filter { member ->
            val deptOk = selectedDepartment == null ||
                member.department.trim().equals(selectedDepartment, ignoreCase = true)
            val queryOk = q.isBlank() || listOf(
                member.displayName,
                member.designation,
                member.displayTitle,
                member.department,
                member.employeeId,
                member.phoneNumber,
                member.email
            ).any { it.lowercase().contains(q) }
            deptOk && queryOk
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ehs_team_contacts_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Dynamic EHS-themed Hero Banner
        item(key = "contacts_hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.linearGradient(
                            listOf(colors.emeraldHeader, colors.emeraldAccent)
                        ),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Contacts,
                                    contentDescription = "EHS Team Contacts",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "EHS Team Contacts",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Auto-synced from teammate login profiles · Instant WhatsApp, Call & Phonebook Save",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(
                                    text = "${approvedMembers.size}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Site Teammates",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.84f)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(
                                    text = "$reachableCount",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "WhatsApp & Call Ready",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.84f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Instant Search Bar + Department Filter Chips
        item(key = "contacts_search_bar") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search name, role, mobile, dept, or EMP ID…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search contacts") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ehs_contacts_search_input")
                )

                if (departments.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedDepartment == null,
                            onClick = { selectedDepartment = null },
                            label = { Text("All (${approvedMembers.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.emeraldSoft,
                                selectedLabelColor = colors.emeraldHeader
                            )
                        )
                        departments.forEach { dept ->
                            FilterChip(
                                selected = selectedDepartment == dept,
                                onClick = {
                                    selectedDepartment = if (selectedDepartment == dept) null else dept
                                },
                                label = { Text(dept) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.emeraldSoft,
                                    selectedLabelColor = colors.emeraldHeader
                                )
                            )
                        }
                    }
                }
            }
        }

        if (filteredMembers.isEmpty()) {
            item(key = "contacts_empty") {
                EmptyModuleState(
                    icon = Icons.Filled.Groups,
                    title = "No matching teammates",
                    subtitle = "Try clearing your search or department filter to view all synced site contacts."
                )
            }
        } else {
            items(
                items = filteredMembers,
                key = { it.effectiveUid },
                contentType = { "ehs_contact_card" }
            ) { member ->
                val isSelf = member.effectiveUid == currentUid
                EhsContactCard(
                    member = member,
                    isSelf = isSelf,
                    onWhatsAppClick = { whatsappTarget = member },
                    onCallClick = { launchDialer(context, member.phoneNumber) },
                    onSaveContactClick = { launchSaveToPhoneContacts(context, member) },
                    onCopyPhoneClick = { copyPhoneToClipboard(context, member.phoneNumber) },
                    onEditMyDetails = onEditMyDetails
                )
            }
        }

        item(key = "contacts_bottom_spacer") {
            Spacer(Modifier.height(16.dp))
        }
    }

    // WhatsApp Quick Safety Template Bottom Sheet
    whatsappTarget?.let { target ->
        ModalBottomSheet(
            onDismissRequest = { whatsappTarget = null },
            containerColor = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UserAvatar(
                        displayName = target.displayName,
                        photoBase64 = target.profilePhotoBase64,
                        size = 44.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "WhatsApp ${target.displayName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${target.displayTitle} · ${target.phoneNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = colors.cardBorder)

                Text(
                    text = "Choose a quick safety message or open direct chat:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                SafetyWhatsAppTemplates.forEach { template ->
                    val isUrgent = template.id == "urgent_hazard"
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (isUrgent) colors.openRedSoft else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isUrgent) colors.openRed.copy(alpha = 0.35f) else colors.cardBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val message = template.buildMessage(target.displayName, siteName)
                                whatsappTarget = null
                                launchWhatsApp(context, target.phoneNumber, message)
                            }
                            .testTag("whatsapp_template_${template.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (isUrgent) Icons.Filled.WarningAmber else Icons.AutoMirrored.Filled.Chat,
                                contentDescription = null,
                                tint = if (isUrgent) colors.openRed else WhatsAppGreen,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = template.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isUrgent) colors.openRed else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = template.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EhsContactCard(
    member: WorkspaceMember,
    isSelf: Boolean,
    onWhatsAppClick: () -> Unit,
    onCallClick: () -> Unit,
    onSaveContactClick: () -> Unit,
    onCopyPhoneClick: () -> Unit,
    onEditMyDetails: () -> Unit
) {
    val colors = SentinelColors.current
    val hasPhone = normalizeWhatsAppDigits(member.phoneNumber) != null

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isSelf) 1.5.dp else 1.dp,
            color = if (isSelf) colors.emeraldHeader.copy(alpha = 0.45f) else colors.cardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ehs_contact_card_${member.effectiveUid}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UserAvatar(
                    displayName = member.displayName,
                    photoBase64 = member.profilePhotoBase64,
                    size = 50.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = member.displayName.ifBlank { "Team Member" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isSelf) {
                            StatusPill(
                                label = "YOU",
                                containerColor = colors.emeraldSoft,
                                contentColor = colors.emeraldHeader
                            )
                        }
                    }
                    Text(
                        text = member.displayTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.emeraldHeader,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaParts = listOfNotNull(
                        member.department.takeIf { it.isNotBlank() },
                        member.employeeId.takeIf { it.isNotBlank() }?.let { "ID: $it" }
                    )
                    if (metaParts.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Badge,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = metaParts.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (isSelf) {
                    IconButton(
                        onClick = onEditMyDetails,
                        modifier = Modifier.testTag("edit_my_contact_details_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit my contact details",
                            tint = colors.emeraldHeader
                        )
                    }
                }
            }

            if (hasPhone) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = colors.mutedSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = member.phoneNumber,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (member.email.isNotBlank()) {
                                Text(
                                    text = member.email,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = onCopyPhoneClick,
                            modifier = Modifier.testTag("contact_copy_button_${member.effectiveUid}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy mobile number",
                                tint = colors.emeraldHeader,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onWhatsAppClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WhatsAppGreen,
                            contentColor = Color.White
                        ),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("contact_whatsapp_button_${member.effectiveUid}")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("WhatsApp", fontWeight = FontWeight.Bold, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = onCallClick,
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("contact_call_button_${member.effectiveUid}")
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Call", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = onSaveContactClick,
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("contact_save_button_${member.effectiveUid}")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            } else {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = colors.wipAmberSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isSelf) {
                                "Add your mobile number so teammates can reach you on WhatsApp or Call."
                            } else {
                                "Mobile number will sync once this teammate updates their login details."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.wipAmber,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelf) {
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(onClick = onEditMyDetails) {
                                Text("Add Now")
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun normalizeWhatsAppDigits(rawPhone: String): String? {
    val trimmed = rawPhone.trim()
    if (trimmed.isEmpty()) return null
    val digitsOnly = trimmed.filter { it.isDigit() }
    if (digitsOnly.length < 7) return null
    return when {
        trimmed.startsWith("+") -> digitsOnly
        digitsOnly.length == 10 -> "91$digitsOnly"
        digitsOnly.startsWith("0") && digitsOnly.length == 11 -> "91${digitsOnly.drop(1)}"
        else -> digitsOnly
    }
}

private fun launchWhatsApp(context: Context, rawPhone: String, prefilledMessage: String) {
    val waDigits = normalizeWhatsAppDigits(rawPhone)
    if (waDigits == null) {
        Toast.makeText(context, "Valid mobile number not available for WhatsApp.", Toast.LENGTH_SHORT).show()
        return
    }
    val encodedMsg = runCatching { URLEncoder.encode(prefilledMessage, "UTF-8") }.getOrDefault("")
    val url = "https://wa.me/$waDigits?text=$encodedMsg"
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "Unable to open WhatsApp on this device.", Toast.LENGTH_SHORT).show()
    }
}

private fun launchDialer(context: Context, rawPhone: String) {
    val cleanPhone = rawPhone.trim()
    if (cleanPhone.isBlank()) {
        Toast.makeText(context, "No phone number available.", Toast.LENGTH_SHORT).show()
        return
    }
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(cleanPhone)}"))
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "No dialer app found on this device.", Toast.LENGTH_SHORT).show()
    }
}

private fun launchSaveToPhoneContacts(context: Context, member: WorkspaceMember) {
    val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
        type = ContactsContract.RawContacts.CONTENT_TYPE
        putExtra(ContactsContract.Intents.Insert.NAME, member.displayName)
        if (member.phoneNumber.isNotBlank()) {
            putExtra(ContactsContract.Intents.Insert.PHONE, member.phoneNumber)
        }
        if (member.email.isNotBlank()) {
            putExtra(ContactsContract.Intents.Insert.EMAIL, member.email)
        }
        if (member.displayTitle.isNotBlank()) {
            putExtra(ContactsContract.Intents.Insert.JOB_TITLE, member.displayTitle)
        }
        if (member.department.isNotBlank()) {
            putExtra(ContactsContract.Intents.Insert.COMPANY, member.department)
        }
    }
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "Unable to open Contacts app on this device.", Toast.LENGTH_SHORT).show()
    }
}

private fun copyPhoneToClipboard(context: Context, rawPhone: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("EHS Teammate Mobile", rawPhone))
    Toast.makeText(context, "Mobile number copied: $rawPhone", Toast.LENGTH_SHORT).show()
}
