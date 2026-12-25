package com.example.data.library

enum class SafetyLibraryCategory(
    val id: String,
    val order: Int,
    val titleEn: String,
    val titleHi: String,
    val shortLabel: String
) {
    GENERAL_SAFETY("general_safety", 1, "General Safety Awareness", "सामान्य सुरक्षा जागरूकता", "General Safety"),
    LIFE_SAVING_RULES("life_saving_rules", 2, "Life-Saving Rules", "जीवन रक्षक नियम", "Life-Saving"),
    PPE_AWARENESS("ppe_awareness", 3, "PPE Awareness", "पीपीई जागरूकता", "PPE"),
    WORKING_AT_HEIGHT("working_at_height", 4, "Working at Height", "ऊंचाई पर कार्य सुरक्षा", "Height"),
    SCAFFOLDING_LADDER("scaffolding_ladder", 5, "Scaffolding and Ladder Safety", "मचान और सीढ़ी सुरक्षा", "Scaffold/Ladder"),
    ELECTRICAL_LOTO("electrical_loto", 6, "Electrical Safety and LOTO", "विद्युत सुरक्षा और LOTO", "Electrical/LOTO"),
    LIFTING_RIGGING("lifting_rigging", 7, "Lifting and Rigging Safety", "लिफ्टिंग और रिगिंग सुरक्षा", "Lifting/Rigging"),
    TOOLS_EQUIPMENT("tools_equipment", 8, "Tools and Equipment Safety", "उपकरण और मशीनरी सुरक्षा", "Tools/Equip"),
    FIRE_EMERGENCY("fire_emergency", 9, "Fire and Emergency Response", "अग्नि सुरक्षा और आपात प्रतिक्रिया", "Fire/Emergency"),
    CONFINED_SPACE("confined_space", 10, "Confined Space Safety", "सीमित स्थान सुरक्षा", "Confined Space"),
    EXCAVATION("excavation", 11, "Excavation Safety", "खुदाई सुरक्षा", "Excavation"),
    CHEMICAL_SAFETY("chemical_safety", 12, "Chemical Safety", "रासायनिक सुरक्षा", "Chemical"),
    HOUSEKEEPING_STORAGE("housekeeping_storage", 13, "Housekeeping and Material Storage", "हाउसकीपिंग और सामग्री भंडारण", "Housekeeping"),
    ENVIRONMENTAL_SAFETY("environmental_safety", 14, "Environmental Safety", "पर्यावरण सुरक्षा", "Environment"),
    BEHAVIOUR_BASED_SAFETY("behaviour_based_safety", 15, "Behaviour-Based Safety", "व्यवहार आधारित सुरक्षा (BBS)", "BBS"),
    STOP_WORK_AUTHORITY("stop_work_authority", 16, "Stop Work Authority", "स्टॉप वर्क अथॉरिटी", "Stop Work"),
    TOOLBOX_TALKS("toolbox_talks", 17, "Toolbox Talks", "टूलबॉक्स टॉक (TBT)", "Toolbox Talks"),
    DEFINITIONS_ABBREVIATIONS("definitions_abbreviations", 18, "Safety Definitions and Abbreviations", "सुरक्षा परिभाषाएं और संक्षिप्ताक्षर", "Definitions"),
    CLEANROOM_SEMICONDUCTOR("cleanroom_semiconductor", 19, "Cleanroom and Semiconductor Construction Safety", "क्लीनरूम और सेमीकंडक्टर सुरक्षा", "Cleanroom/Semi"),
    CHECKLISTS_TRAINING("checklists_training", 20, "Safety Checklists and Training Records", "सुरक्षा चेकलिस्ट और प्रशिक्षण रिकॉर्ड", "Checklists");

    companion object {
        fun fromId(raw: String?): SafetyLibraryCategory =
            entries.firstOrNull { it.id == raw } ?: GENERAL_SAFETY
    }
}

enum class LibraryContentType(
    val storageValue: String,
    val labelEn: String,
    val labelHi: String
) {
    POSTER("POSTER", "Poster", "पोस्टर"),
    INFOGRAPHIC("INFOGRAPHIC", "Infographic", "इन्फोग्राफिक"),
    TBT("TBT", "Toolbox Talk", "टूलबॉक्स टॉक"),
    CHECKLIST("CHECKLIST", "Checklist", "चेकलिस्ट"),
    DEFINITION("DEFINITION", "Definition", "परिभाषा"),
    INSTRUCTION("INSTRUCTION", "Instruction", "निर्देश"),
    DOCUMENT_PDF("DOCUMENT_PDF", "PDF Document", "पीडीएफ दस्तावेज़");

    companion object {
        fun fromStorage(raw: String?): LibraryContentType =
            entries.firstOrNull { it.storageValue == raw } ?: INSTRUCTION
    }
}

enum class LibraryOriginType(
    val storageValue: String,
    val badgeEn: String,
    val badgeHi: String
) {
    EXTRACTED("EXTRACTED", "Standard Guide", "मानक गाइड"),
    PROPOSED("PROPOSED", "Supplemental", "अतिरिक्त विषय"),
    ADMIN("ADMIN", "Site Published", "साइट द्वारा जोड़ा गया");

    companion object {
        fun fromStorage(raw: String?): LibraryOriginType =
            entries.firstOrNull { it.storageValue == raw } ?: ADMIN
    }
}

enum class LibraryLanguageSupport(
    val storageValue: String,
    val label: String
) {
    EN("EN", "English"),
    HI("HI", "Hindi"),
    BILINGUAL("BILINGUAL", "English + Hindi");

    companion object {
        fun fromStorage(raw: String?): LibraryLanguageSupport =
            entries.firstOrNull { it.storageValue == raw } ?: BILINGUAL
    }
}

enum class LibraryLanguageMode(val label: String) {
    ENGLISH("English"),
    HINDI("हिंदी")
}

enum class PosterPaperSize(
    val label: String,
    val widthPoints: Int,
    val heightPoints: Int
) {
    A4("A4 (210×297 mm)", 595, 842),
    A3("A3 (297×420 mm)", 842, 1191)
}

enum class LibraryAttachmentType(val storageValue: String) {
    NONE("NONE"),
    PDF("PDF"),
    IMAGE("IMAGE");

    companion object {
        fun fromStorage(raw: String?): LibraryAttachmentType =
            entries.firstOrNull { it.storageValue == raw } ?: NONE
    }
}

data class SafetyLibraryDetails(
    val hazardsEn: List<String> = emptyList(),
    val hazardsHi: List<String> = emptyList(),
    val preventiveControlsEn: List<String> = emptyList(),
    val preventiveControlsHi: List<String> = emptyList(),
    val dosEn: List<String> = emptyList(),
    val dosHi: List<String> = emptyList(),
    val dontsEn: List<String> = emptyList(),
    val dontsHi: List<String> = emptyList(),
    val requiredPpeEn: List<String> = emptyList(),
    val requiredPpeHi: List<String> = emptyList(),
    val tbtPurposeEn: String = "",
    val tbtPurposeHi: String = "",
    val tbtConsequencesEn: List<String> = emptyList(),
    val tbtConsequencesHi: List<String> = emptyList(),
    val tbtQuestionsEn: List<String> = emptyList(),
    val tbtQuestionsHi: List<String> = emptyList(),
    val glossaryAbbreviation: String = "",
    val glossaryFullFormEn: String = "",
    val glossaryFullFormHi: String = "",
    val checklistItemsEn: List<String> = emptyList(),
    val checklistItemsHi: List<String> = emptyList(),
    val diagramKey: String = ""
) {
    companion object {
        fun toJson(d: SafetyLibraryDetails): String = org.json.JSONObject().apply {
            if (d.hazardsEn.isNotEmpty()) put("hazardsEn", org.json.JSONArray(d.hazardsEn))
            if (d.hazardsHi.isNotEmpty()) put("hazardsHi", org.json.JSONArray(d.hazardsHi))
            if (d.preventiveControlsEn.isNotEmpty()) put("preventiveControlsEn", org.json.JSONArray(d.preventiveControlsEn))
            if (d.preventiveControlsHi.isNotEmpty()) put("preventiveControlsHi", org.json.JSONArray(d.preventiveControlsHi))
            if (d.dosEn.isNotEmpty()) put("dosEn", org.json.JSONArray(d.dosEn))
            if (d.dosHi.isNotEmpty()) put("dosHi", org.json.JSONArray(d.dosHi))
            if (d.dontsEn.isNotEmpty()) put("dontsEn", org.json.JSONArray(d.dontsEn))
            if (d.dontsHi.isNotEmpty()) put("dontsHi", org.json.JSONArray(d.dontsHi))
            if (d.requiredPpeEn.isNotEmpty()) put("requiredPpeEn", org.json.JSONArray(d.requiredPpeEn))
            if (d.requiredPpeHi.isNotEmpty()) put("requiredPpeHi", org.json.JSONArray(d.requiredPpeHi))
            if (d.tbtPurposeEn.isNotEmpty()) put("tbtPurposeEn", d.tbtPurposeEn)
            if (d.tbtPurposeHi.isNotEmpty()) put("tbtPurposeHi", d.tbtPurposeHi)
            if (d.tbtConsequencesEn.isNotEmpty()) put("tbtConsequencesEn", org.json.JSONArray(d.tbtConsequencesEn))
            if (d.tbtConsequencesHi.isNotEmpty()) put("tbtConsequencesHi", org.json.JSONArray(d.tbtConsequencesHi))
            if (d.tbtQuestionsEn.isNotEmpty()) put("tbtQuestionsEn", org.json.JSONArray(d.tbtQuestionsEn))
            if (d.tbtQuestionsHi.isNotEmpty()) put("tbtQuestionsHi", org.json.JSONArray(d.tbtQuestionsHi))
            if (d.glossaryAbbreviation.isNotEmpty()) put("glossaryAbbreviation", d.glossaryAbbreviation)
            if (d.glossaryFullFormEn.isNotEmpty()) put("glossaryFullFormEn", d.glossaryFullFormEn)
            if (d.glossaryFullFormHi.isNotEmpty()) put("glossaryFullFormHi", d.glossaryFullFormHi)
            if (d.checklistItemsEn.isNotEmpty()) put("checklistItemsEn", org.json.JSONArray(d.checklistItemsEn))
            if (d.checklistItemsHi.isNotEmpty()) put("checklistItemsHi", org.json.JSONArray(d.checklistItemsHi))
            if (d.diagramKey.isNotEmpty()) put("diagramKey", d.diagramKey)
        }.toString()

        fun fromJson(raw: String?): SafetyLibraryDetails {
            if (raw.isNullOrBlank()) return SafetyLibraryDetails()
            return runCatching {
                val o = org.json.JSONObject(raw)
                fun list(k: String): List<String> {
                    val arr = o.optJSONArray(k) ?: return emptyList()
                    return List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
                }
                SafetyLibraryDetails(
                    hazardsEn = list("hazardsEn"),
                    hazardsHi = list("hazardsHi"),
                    preventiveControlsEn = list("preventiveControlsEn"),
                    preventiveControlsHi = list("preventiveControlsHi"),
                    dosEn = list("dosEn"),
                    dosHi = list("dosHi"),
                    dontsEn = list("dontsEn"),
                    dontsHi = list("dontsHi"),
                    requiredPpeEn = list("requiredPpeEn"),
                    requiredPpeHi = list("requiredPpeHi"),
                    tbtPurposeEn = o.optString("tbtPurposeEn"),
                    tbtPurposeHi = o.optString("tbtPurposeHi"),
                    tbtConsequencesEn = list("tbtConsequencesEn"),
                    tbtConsequencesHi = list("tbtConsequencesHi"),
                    tbtQuestionsEn = list("tbtQuestionsEn"),
                    tbtQuestionsHi = list("tbtQuestionsHi"),
                    glossaryAbbreviation = o.optString("glossaryAbbreviation"),
                    glossaryFullFormEn = o.optString("glossaryFullFormEn"),
                    glossaryFullFormHi = o.optString("glossaryFullFormHi"),
                    checklistItemsEn = list("checklistItemsEn"),
                    checklistItemsHi = list("checklistItemsHi"),
                    diagramKey = o.optString("diagramKey")
                )
            }.getOrDefault(SafetyLibraryDetails())
        }
    }
}

data class SafetyLibraryItem(
    val id: String,
    val overrideBundledId: String = "",
    val isCloudBacked: Boolean = false,
    val workspaceId: String = "",
    val createdByName: String = "SENTRIX EHS",
    val category: SafetyLibraryCategory,
    val contentType: LibraryContentType,
    val originType: LibraryOriginType,
    val languageSupport: LibraryLanguageSupport = LibraryLanguageSupport.BILINGUAL,
    val workActivity: String = "General Site Work",
    val titleEn: String,
    val titleHi: String = "",
    val shortDescriptionEn: String,
    val shortDescriptionHi: String = "",
    val safetyMessageEn: String = "",
    val safetyMessageHi: String = "",
    val sourceDocument: String,
    val sourcePages: String = "",
    val verificationNote: String = "",
    val details: SafetyLibraryDetails = SafetyLibraryDetails(),
    val attachmentType: LibraryAttachmentType = LibraryAttachmentType.NONE,
    val attachmentFileName: String = "",
    val attachmentMimeType: String = "",
    val attachmentSizeBytes: Int = 0,
    val attachmentChunkCount: Int = 0,
    val attachmentRevisionId: String = "",
    val archived: Boolean = false,
    val updatedAtMillis: Long = 0L
) {
    fun titleFor(mode: LibraryLanguageMode): String =
        if (mode == LibraryLanguageMode.HINDI && titleHi.isNotBlank()) titleHi else titleEn

    fun descriptionFor(mode: LibraryLanguageMode): String =
        if (mode == LibraryLanguageMode.HINDI && shortDescriptionHi.isNotBlank()) shortDescriptionHi else shortDescriptionEn

    fun safetyMessageFor(mode: LibraryLanguageMode): String =
        if (mode == LibraryLanguageMode.HINDI && safetyMessageHi.isNotBlank()) safetyMessageHi else safetyMessageEn

    fun hazardsFor(mode: LibraryLanguageMode): List<String> =
        if (mode == LibraryLanguageMode.HINDI && details.hazardsHi.isNotEmpty()) details.hazardsHi else details.hazardsEn

    fun controlsFor(mode: LibraryLanguageMode): List<String> =
        if (mode == LibraryLanguageMode.HINDI && details.preventiveControlsHi.isNotEmpty()) details.preventiveControlsHi else details.preventiveControlsEn

    fun dosFor(mode: LibraryLanguageMode): List<String> =
        if (mode == LibraryLanguageMode.HINDI && details.dosHi.isNotEmpty()) details.dosHi else details.dosEn

    fun dontsFor(mode: LibraryLanguageMode): List<String> =
        if (mode == LibraryLanguageMode.HINDI && details.dontsHi.isNotEmpty()) details.dontsHi else details.dontsEn

    fun ppeFor(mode: LibraryLanguageMode): List<String> =
        if (mode == LibraryLanguageMode.HINDI && details.requiredPpeHi.isNotEmpty()) details.requiredPpeHi else details.requiredPpeEn

    fun checklistFor(mode: LibraryLanguageMode): List<String> =
        if (mode == LibraryLanguageMode.HINDI && details.checklistItemsHi.isNotEmpty()) details.checklistItemsHi else details.checklistItemsEn

    fun sourceCitation(): String = when {
        sourceDocument.isBlank() -> "SENTRIX Library"
        sourcePages.isBlank() -> sourceDocument
        else -> "$sourceDocument • $sourcePages"
    }

    val isVisualPoster: Boolean
        get() = contentType == LibraryContentType.POSTER || contentType == LibraryContentType.INFOGRAPHIC
}

data class SafetyLibraryFilterState(
    val query: String = "",
    val category: SafetyLibraryCategory? = null,
    val contentType: LibraryContentType? = null,
    val workActivity: String? = null,
    val language: LibraryLanguageSupport? = null,
    val includeArchived: Boolean = false
)

object SafetyLibrarySearchEngine {
    fun mergeCatalog(
        bundled: List<SafetyLibraryItem>,
        cloudItems: List<SafetyLibraryItem>
    ): List<SafetyLibraryItem> {
        val overridesByBundledId = cloudItems
            .filter { it.overrideBundledId.isNotBlank() }
            .associateBy { it.overrideBundledId }
        val standaloneCloud = cloudItems.filter { it.overrideBundledId.isBlank() }
        val mergedBundled = bundled.map { base -> overridesByBundledId[base.id] ?: base }
        return standaloneCloud + mergedBundled
    }

    fun filter(
        items: List<SafetyLibraryItem>,
        state: SafetyLibraryFilterState
    ): List<SafetyLibraryItem> {
        val q = state.query.trim().lowercase()
        return items.filter { item ->
            if (!state.includeArchived && item.archived) return@filter false
            if (state.category != null && item.category != state.category) return@filter false
            if (state.contentType != null && item.contentType != state.contentType) return@filter false
            if (!state.workActivity.isNullOrBlank() &&
                !item.workActivity.equals(state.workActivity, ignoreCase = true)
            ) return@filter false
            if (q.isEmpty()) return@filter true

            val haystack = buildString {
                append(item.titleEn).append(' ')
                append(item.titleHi).append(' ')
                append(item.shortDescriptionEn).append(' ')
                append(item.shortDescriptionHi).append(' ')
                append(item.safetyMessageEn).append(' ')
                append(item.safetyMessageHi).append(' ')
                append(item.workActivity).append(' ')
                append(item.category.titleEn).append(' ')
                append(item.category.titleHi).append(' ')
                append(item.details.glossaryAbbreviation).append(' ')
                append(item.details.glossaryFullFormEn).append(' ')
                append(item.details.glossaryFullFormHi).append(' ')
                item.details.hazardsEn.forEach { append(it).append(' ') }
                item.details.preventiveControlsEn.forEach { append(it).append(' ') }
            }.lowercase()
            haystack.contains(q)
        }
    }
}
