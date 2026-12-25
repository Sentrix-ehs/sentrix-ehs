package com.example.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Hardware
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Stairs
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.library.SafetyLibraryCategory

data class CategoryEmblemStyle(
    val icon: ImageVector,
    val containerColor: Color,
    val iconColor: Color
)

object SafetyCategoryEmblems {
    fun styleFor(category: SafetyLibraryCategory): CategoryEmblemStyle = when (category) {
        SafetyLibraryCategory.GENERAL_SAFETY -> CategoryEmblemStyle(Icons.Filled.HealthAndSafety, Color(0xFFD6F1E6), Color(0xFF044E39))
        SafetyLibraryCategory.LIFE_SAVING_RULES -> CategoryEmblemStyle(Icons.Filled.GppGood, Color(0xFFFDE8E8), Color(0xFFB91C1C))
        SafetyLibraryCategory.PPE_AWARENESS -> CategoryEmblemStyle(Icons.Filled.Engineering, Color(0xFFE0F2FE), Color(0xFF0369A1))
        SafetyLibraryCategory.WORKING_AT_HEIGHT -> CategoryEmblemStyle(Icons.Filled.Architecture, Color(0xFFFFEDD5), Color(0xFFC2410C))
        SafetyLibraryCategory.SCAFFOLDING_LADDER -> CategoryEmblemStyle(Icons.Filled.Stairs, Color(0xFFFEF3C7), Color(0xFFB45309))
        SafetyLibraryCategory.ELECTRICAL_LOTO -> CategoryEmblemStyle(Icons.Filled.Bolt, Color(0xFFFEF9C3), Color(0xFFA16207))
        SafetyLibraryCategory.LIFTING_RIGGING -> CategoryEmblemStyle(Icons.Filled.PrecisionManufacturing, Color(0xFFE0E7FF), Color(0xFF3730A3))
        SafetyLibraryCategory.TOOLS_EQUIPMENT -> CategoryEmblemStyle(Icons.Filled.Build, Color(0xFFF1F5F9), Color(0xFF334155))
        SafetyLibraryCategory.FIRE_EMERGENCY -> CategoryEmblemStyle(Icons.Filled.LocalFireDepartment, Color(0xFFFEE2E2), Color(0xFFDC2626))
        SafetyLibraryCategory.CONFINED_SPACE -> CategoryEmblemStyle(Icons.Filled.Sensors, Color(0xFFF3E8FF), Color(0xFF7E22CE))
        SafetyLibraryCategory.EXCAVATION -> CategoryEmblemStyle(Icons.Filled.Construction, Color(0xFFFFF1E6), Color(0xFF9A3412))
        SafetyLibraryCategory.CHEMICAL_SAFETY -> CategoryEmblemStyle(Icons.Filled.Science, Color(0xFFEDE9FE), Color(0xFF6D28D9))
        SafetyLibraryCategory.HOUSEKEEPING_STORAGE -> CategoryEmblemStyle(Icons.Filled.CleaningServices, Color(0xFFDCFCE7), Color(0xFF15803D))
        SafetyLibraryCategory.ENVIRONMENTAL_SAFETY -> CategoryEmblemStyle(Icons.Filled.Eco, Color(0xFFD1FAE5), Color(0xFF047857))
        SafetyLibraryCategory.BEHAVIOUR_BASED_SAFETY -> CategoryEmblemStyle(Icons.Filled.Psychology, Color(0xFFE0F2FE), Color(0xFF0284C7))
        SafetyLibraryCategory.STOP_WORK_AUTHORITY -> CategoryEmblemStyle(Icons.Filled.PanTool, Color(0xFFFEE2E2), Color(0xFF991B1B))
        SafetyLibraryCategory.TOOLBOX_TALKS -> CategoryEmblemStyle(Icons.Filled.Campaign, Color(0xFFFFEDD5), Color(0xFFEA580C))
        SafetyLibraryCategory.DEFINITIONS_ABBREVIATIONS -> CategoryEmblemStyle(Icons.AutoMirrored.Filled.MenuBook, Color(0xFFECFCCB), Color(0xFF3F6212))
        SafetyLibraryCategory.CLEANROOM_SEMICONDUCTOR -> CategoryEmblemStyle(Icons.Filled.Hardware, Color(0xFFCFFAFE), Color(0xFF0E7490))
        SafetyLibraryCategory.CHECKLISTS_TRAINING -> CategoryEmblemStyle(Icons.Filled.Checklist, Color(0xFFD6F1E6), Color(0xFF065F46))
    }
}

@Composable
fun SafetyCategoryEmblemBadge(
    category: SafetyLibraryCategory,
    size: Dp = 44.dp
) {
    val style = SafetyCategoryEmblems.styleFor(category)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(style.containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = style.icon,
            contentDescription = category.titleEn,
            tint = style.iconColor,
            modifier = Modifier.size(size * 0.55f)
        )
    }
}
