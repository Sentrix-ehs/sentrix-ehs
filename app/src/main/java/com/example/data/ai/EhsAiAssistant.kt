package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.EhsCatalog
import com.example.data.model.ObservationType
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "EhsAiAssistant"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiSafetyAnalysis(
    val observationType: ObservationType,
    val category: String,
    val riskLevel: String,
    val hazardSummary: String,
    val correctiveMeasure: String,
    val ppeNotes: String,
    val detectedHazards: List<String>
)

data class AiReportSnapshot(
    val siteName: String,
    val companyName: String,
    val reportDate: String,
    val safeManHoursText: String,
    val latestManpowerSummary: String,
    val openObservations: Int,
    val wipObservations: Int,
    val closedObservations: Int,
    val topOpenFindings: List<String>,
    val goodPracticesCount: Int,
    val permitsCount: Int,
    val tbtsCount: Int,
    val checklistsCount: Int,
    val nearMissCount: Int,
    val openCapaCount: Int,
    val firstAidCount: Int,
    val expiringCertsCount: Int
)

/**
 * Cloud Gemini AI service backed by Firebase AI Logic (`Firebase.ai`) and App Check.
 * Uses `gemini-4-hydrogen` (`ThinkingLevel.LOW`) with automatic split-timeout failover
 * to `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) on transient failures only.
 */
object EhsAiAssistant {

    private val safetyPhotoSchema = Schema.obj(
        properties = mapOf(
            "observationType" to Schema.enumeration(
                values = listOf("UNSAFE_ACT", "UNSAFE_CONDITION"),
                description = "Classify whether the main issue is an Unsafe Act or Unsafe Condition."
            ),
            "category" to Schema.enumeration(
                values = EhsCatalog.categories,
                description = "Best matching EHS hazard category from the allowed site catalog."
            ),
            "riskLevel" to Schema.enumeration(
                values = listOf("LOW", "MEDIUM", "HIGH", "CRITICAL"),
                description = "Estimated site safety risk level."
            ),
            "hazardSummary" to Schema.string(
                description = "Concise, professional 2-3 sentence EHS observation description."
            ),
            "correctiveMeasure" to Schema.string(
                description = "Specific immediate and preventive corrective action following Hierarchy of Controls."
            ),
            "ppeNotes" to Schema.string(
                description = "Short note on required PPE, barricading, or permit verification."
            ),
            "detectedHazards" to Schema.array(
                items = Schema.string(),
                description = "Up to 5 short bullet phrases identifying visible hazards."
            )
        )
    )

    private val systemPrompt = content("system") {
        text(
            "You are an experienced Industrial Construction & Cleanroom EHS Safety Officer assisting site teams in SENTRIX. " +
                "Write crisp, practical, OSHA/ISO-45001-aligned observations and briefings with zero fluff or hallucinated metrics."
        )
    }

    private fun createPhotoModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = safetyPhotoSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun createReportModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryPhotoModel by lazy { createPhotoModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackPhotoModel by lazy { createPhotoModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }
    private val primaryReportModel by lazy { createReportModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackReportModel by lazy { createReportModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeSafetyPhoto(
        bitmap: Bitmap,
        locationHint: String = "",
        extraContext: String = ""
    ): Result<AiSafetyAnalysis> = try {
        val safeBitmap = scaleBitmapForAi(bitmap, maxDim = 1024)
        val promptContent = content {
            image(safeBitmap)
            text(
                buildString {
                    append("Inspect this construction/industrial site photo carefully for EHS hazards, unsafe acts, or unsafe conditions. ")
                    if (locationHint.isNotBlank()) append("Site location: ${locationHint.trim()}. ")
                    if (extraContext.isNotBlank()) append("Officer note: ${extraContext.trim()}. ")
                    append("Respond strictly matching the JSON schema. Be specific about visible evidence only; if the image looks generally compliant, classify risk as LOW and recommend maintaining controls.")
                }
            )
        }

        val jsonText = runWithFallback(primaryPhotoModel, fallbackPhotoModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            Result.failure(IllegalStateException("AI returned an empty analysis. Please retry with a clearer photo."))
        } else {
            val obj = JSONObject(jsonText)
            val rawType = obj.optString("observationType", "UNSAFE_CONDITION")
            val rawCategory = obj.optString("category", EhsCatalog.categories.first())
            val matchedCategory = EhsCatalog.categories.firstOrNull {
                it.equals(rawCategory, ignoreCase = true)
            } ?: EhsCatalog.categories.first()
            val hazardsArr = obj.optJSONArray("detectedHazards")
            val hazards = if (hazardsArr != null) {
                (0 until hazardsArr.length()).mapNotNull { i ->
                    hazardsArr.optString(i).trim().takeIf { it.isNotEmpty() }
                }
            } else emptyList()

            Result.success(
                AiSafetyAnalysis(
                    observationType = ObservationType.fromStorage(rawType),
                    category = matchedCategory,
                    riskLevel = obj.optString("riskLevel", "MEDIUM").uppercase(),
                    hazardSummary = obj.optString("hazardSummary").trim(),
                    correctiveMeasure = obj.optString("correctiveMeasure").trim(),
                    ppeNotes = obj.optString("ppeNotes").trim(),
                    detectedHazards = hazards
                )
            )
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "AI safety photo analysis timed out", e)
        Result.failure(IllegalStateException("AI analysis timed out. Please check signal and try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "AI safety photo analysis failed", e)
        Result.failure(e)
    }

    /**
     * Streams a ready-to-share Daily Shift Briefing, Management Executive Summary,
     * or Toolbox Talk (TBT) / CAPA Draft built strictly from live workspace figures.
     */
    fun streamReportDraft(
        mode: AiDraftMode,
        snapshot: AiReportSnapshot,
        customFocus: String = ""
    ): Flow<String> = flow {
        val prompt = buildString {
            appendLine("Draft a ${mode.promptLabel} using ONLY the verified site data below. Do not invent numbers or dates.")
            appendLine()
            appendLine("Site: ${snapshot.companyName} — ${snapshot.siteName}")
            appendLine("Report Date: ${snapshot.reportDate}")
            appendLine("Safe Man-Hours (cumulative): ${snapshot.safeManHoursText}")
            appendLine("Latest Manpower Log: ${snapshot.latestManpowerSummary}")
            appendLine("Observations: ${snapshot.openObservations} Open, ${snapshot.wipObservations} WIP, ${snapshot.closedObservations} Closed")
            appendLine("Good Practices: ${snapshot.goodPracticesCount}")
            appendLine("Permits: ${snapshot.permitsCount} · TBTs: ${snapshot.tbtsCount} · Checklists: ${snapshot.checklistsCount}")
            appendLine("Incidents: ${snapshot.nearMissCount} Near Miss · ${snapshot.openCapaCount} Open CAPA · ${snapshot.firstAidCount} First Aid")
            appendLine("Expiring/Expired TPI & PPE Certificates: ${snapshot.expiringCertsCount}")
            if (snapshot.topOpenFindings.isNotEmpty()) {
                appendLine("Recent Open Findings:")
                snapshot.topOpenFindings.take(6).forEach { appendLine("- $it") }
            }
            if (customFocus.isNotBlank()) {
                appendLine("Focus / Extra Request: ${customFocus.trim()}")
            }
            appendLine()
            appendLine(mode.formatInstructions)
        }

        val emittedAny = runWithFallback(primaryReportModel, fallbackReportModel) { model ->
            var hasText = false
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    hasText = true
                    buffer.append(delta)
                    emit(buffer.toString())
                }
            }
            hasText
        }
        if (!emittedAny) {
            throw IllegalStateException("AI returned an empty draft. Please try again.")
        }
    }

    private fun scaleBitmapForAi(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        val longest = maxOf(w, h)
        if (longest <= maxDim) return source
        val ratio = maxDim.toFloat() / longest.toFloat()
        return Bitmap.createScaledBitmap(
            source,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}

enum class AiDraftMode(
    val label: String,
    val promptLabel: String,
    val formatInstructions: String
) {
    SHIFT_BRIEFING(
        label = "Daily Shift Briefing",
        promptLabel = "WhatsApp-ready Daily EHS Shift Briefing",
        formatInstructions = "Keep it crisp, scannable with plain emoji-free section labels, under 180 words, highlighting safe man-hours, open high-priority actions, permits/TBTs, and expiring certificates."
    ),
    EXECUTIVE_SUMMARY(
        label = "Management Summary",
        promptLabel = "Formal Management EHS Executive Summary",
        formatInstructions = "Structure into 4 concise sections: Safety Performance Snapshot, Key Open Risks & Controls, Compliance & Permits Status, and Immediate Priorities for Next Shift."
    ),
    TBT_TALKING_POINTS(
        label = "5-Min TBT Draft",
        promptLabel = "5-minute Toolbox Talk (TBT) script tailored to the site's current open findings",
        formatInstructions = "Include Title, Why It Matters, 5 practical Dos/Don'ts for technicians, and 2 quick check-for-understanding questions."
    )
}
