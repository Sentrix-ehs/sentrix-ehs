package com.example.data.incidents

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.excel.StyledXlsxWriter
import com.example.data.media.PhotoProcessor
import com.example.data.model.EhsPhoto
import com.example.data.model.SiteProfile
import java.io.OutputStream

object IncidentExporter {

    fun writeNearMissXlsx(records: List<NearMissRecord>, siteProfile: SiteProfile?, outputStream: OutputStream) {
        val headers = listOf(
            "Report No.", "Date", "Time", "Title", "Location", "Department",
            "Reported By", "Severity", "Status", "Description", "Hazards", "Root Cause",
            "Corrective Actions", "Preventive Actions"
        )
        val rows = records.map { r ->
            listOf(
                r.formattedSerial, r.displayDate, r.time, r.title, r.location, r.department,
                r.reportedBy, r.severity.label, r.status.label, r.description,
                r.details.hazards.joinToString("; "),
                r.details.rootCauseSummary.ifBlank { r.details.fiveWhys.lastOrNull().orEmpty() },
                r.details.correctiveActions.joinToString("; ") { "${it.action} [${it.status.label}]" },
                r.details.preventiveActions.joinToString("; ") { "${it.action} (${it.controlLevel.label})" }
            )
        }
        val siteName = siteProfile?.siteName?.ifBlank { siteProfile.companyName }
            ?: siteProfile?.companyName
            ?: "SENTRIX"
        StyledXlsxWriter.writeStandardRegister(
            sheetTitle = "Near Miss",
            siteBannerText = "Name of the Site: $siteName — Near Miss Register",
            subtitleText = siteProfile?.headerSubtitle.orEmpty(),
            headers = headers,
            colWidths = listOf(14.0, 14.0, 10.0, 22.0, 18.0, 16.0, 18.0, 13.0, 14.0, 28.0, 22.0, 24.0, 26.0, 26.0),
            rows = rows,
            centeredCols = setOf(0, 1, 2, 7, 8),
            statusColIndex = 8,
            outputStream = outputStream
        )
    }

    fun writeCapaXlsx(records: List<CapaRecord>, siteProfile: SiteProfile?, outputStream: OutputStream) {
        val headers = listOf(
            "CAPA No.", "Date Raised", "Linked Source", "Title", "Location",
            "Severity", "Status", "Problem Statement", "Root Cause",
            "Corrective Actions", "Preventive Actions", "Verification Notes"
        )
        val rows = records.map { r ->
            listOf(
                r.formattedSerial, r.displayDate, r.linkedSourceSerial, r.title, r.location,
                r.severity.label, r.status.label, r.problemStatement, r.details.rootCauseSummary,
                r.details.correctiveActions.joinToString("; ") { "${it.action} [${it.status.label}]" },
                r.details.preventiveActions.joinToString("; ") { "${it.action} (${it.controlLevel.label})" },
                r.details.verificationNotes
            )
        }
        val siteName = siteProfile?.siteName?.ifBlank { siteProfile.companyName }
            ?: siteProfile?.companyName
            ?: "SENTRIX"
        StyledXlsxWriter.writeStandardRegister(
            sheetTitle = "CAPA Tracker",
            siteBannerText = "Name of the Site: $siteName — CAPA Action Tracker",
            subtitleText = siteProfile?.headerSubtitle.orEmpty(),
            headers = headers,
            colWidths = listOf(14.0, 14.0, 15.0, 22.0, 18.0, 13.0, 14.0, 28.0, 24.0, 26.0, 26.0, 24.0),
            rows = rows,
            centeredCols = setOf(0, 1, 2, 5, 6),
            statusColIndex = 6,
            outputStream = outputStream
        )
    }

    fun writeFirstAidXlsx(
        records: List<FirstAidRecord>,
        photosById: Map<String, EhsPhoto> = emptyMap(),
        siteProfile: SiteProfile?,
        outputStream: OutputStream
    ): com.example.data.excel.ExportPhotoStats {
        val headers = listOf(
            "Case No.", "Date", "Time", "Location", "Injured Person", "Company / Team",
            "Role", "Injury Type", "Body Part", "Incident Description", "Treatment Given",
            "First Aider", "Referral Outcome", "Return to Work", "Follow-Up",
            "Before Photo", "After Photo"
        )
        val beforeMap = mutableMapOf<Int, ByteArray>()
        val afterMap = mutableMapOf<Int, ByteArray>()
        var requested = 0

        val rows = records.mapIndexed { idx, r ->
            if (r.beforePhotoIds.isNotEmpty()) requested++
            if (r.afterPhotoIds.isNotEmpty()) requested++
            val beforeBytes = r.beforePhotoIds.firstNotNullOfOrNull { pid ->
                StyledXlsxWriter.decodeBase64Bytes(photosById[pid]?.dataBase64)
            }
            val afterBytes = r.afterPhotoIds.firstNotNullOfOrNull { pid ->
                StyledXlsxWriter.decodeBase64Bytes(photosById[pid]?.dataBase64)
            }
            if (beforeBytes != null && beforeBytes.isNotEmpty()) beforeMap[idx] = beforeBytes
            if (afterBytes != null && afterBytes.isNotEmpty()) afterMap[idx] = afterBytes

            val beforeBadge = when {
                beforeBytes != null && r.beforePhotoIds.size > 1 -> "+${r.beforePhotoIds.size - 1} more photo(s)"
                beforeBytes == null && r.beforePhotoIds.isNotEmpty() -> "${r.beforePhotoIds.size} photo(s)"
                else -> ""
            }
            val afterBadge = when {
                afterBytes != null && r.afterPhotoIds.size > 1 -> "+${r.afterPhotoIds.size - 1} more photo(s)"
                afterBytes == null && r.afterPhotoIds.isNotEmpty() -> "${r.afterPhotoIds.size} photo(s)"
                else -> ""
            }

            listOf(
                r.formattedSerial, r.displayDate, r.time, r.location, r.injuredPersonName,
                r.companyTeam, r.workerRole, r.injuryType, r.bodyPart, r.incidentDescription,
                r.treatmentGiven, r.firstAiderName, r.referralOutcome.label, r.returnToWorkStatus,
                r.followUpNotes, beforeBadge, afterBadge
            )
        }
        val siteName = siteProfile?.siteName?.ifBlank { siteProfile.companyName }
            ?: siteProfile?.companyName
            ?: "SENTRIX"
        val embedded = StyledXlsxWriter.writeStandardRegister(
            sheetTitle = "First Aid Log",
            siteBannerText = "Name of the Site: $siteName — First Aid Register",
            subtitleText = siteProfile?.headerSubtitle.orEmpty(),
            headers = headers,
            colWidths = listOf(13.0, 14.0, 10.0, 18.0, 18.0, 18.0, 14.0, 16.0, 15.0, 26.0, 24.0, 18.0, 18.0, 16.0, 20.0, 24.0, 24.0),
            rows = rows,
            centeredCols = setOf(0, 1, 2, 12, 13),
            photoColumns = mapOf(15 to beforeMap, 16 to afterMap),
            outputStream = outputStream
        )
        return com.example.data.excel.ExportPhotoStats(
            recordsExported = records.size,
            photosEmbedded = embedded,
            photosRequested = requested
        )
    }

    fun writeFirstAidPdf(
        records: List<FirstAidRecord>,
        photosById: Map<String, EhsPhoto>,
        siteProfile: SiteProfile?,
        outputStream: OutputStream
    ): com.example.data.excel.ExportPhotoStats {
        val doc = PdfDocument()
        val pageW = 595
        val pageH = 842
        val margin = 30f
        val contentW = pageW - margin * 2f
        val hdrBg = Paint().apply { color = com.example.data.pdf.SentrixPdfBranding.NAVY_PRIMARY }
        val photoBg = Paint().apply { color = com.example.data.pdf.SentrixPdfBranding.SOFT_BG }
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 14f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = com.example.data.pdf.SentrixPdfBranding.ICE_SUBTITLE; textSize = 9.5f }
        val boldP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = com.example.data.pdf.SentrixPdfBranding.BODY_INK; textSize = 10.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val secP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = com.example.data.pdf.SentrixPdfBranding.NAVY_PRIMARY; textSize = 9.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val bodyP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = com.example.data.pdf.SentrixPdfBranding.BODY_INK; textSize = 9.2f }
        val border = Paint().apply { color = com.example.data.pdf.SentrixPdfBranding.COOL_BORDER; style = Paint.Style.STROKE; strokeWidth = 0.8f }

        var pageNum = 0
        var embeddedCount = 0
        var requestedCount = 0
        val cols = 3
        val gap = 10f
        val thumbW = ((contentW - gap * (cols - 1)) / cols).toInt()
        val thumbH = 114

        records.forEach { rec ->
            pageNum++
            var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
            var c = page.canvas

            fun drawHeader(cont: Boolean = false) {
                val suffix = if (cont) " (Photos cont.)" else ""
                com.example.data.pdf.SentrixPdfBranding.drawHeader(
                    canvas = c,
                    pageWidth = pageW.toFloat(),
                    headerHeight = 56f,
                    title = "${siteProfile?.companyName ?: "SENTRIX"} — First Aid Case Report",
                    subtitle = "${siteProfile?.headerSubtitle.orEmpty()}  |  ${rec.formattedSerial}$suffix  |  Page $pageNum",
                    margin = margin,
                    titlePaint = titleP,
                    subtitlePaint = subP
                )
                com.example.data.pdf.SentrixPdfBranding.drawFooter(c, pageW.toFloat(), pageH.toFloat(), margin, pageNum)
            }

            drawHeader()
            var y = 78f

            fun ensureSpace(needed: Float) {
                if (y + needed > pageH - 28f) {
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                    c = page.canvas
                    drawHeader(cont = true)
                    y = 74f
                }
            }

            c.drawText("${rec.formattedSerial}   |   Date: ${rec.displayDate} ${rec.time}   |   Location: ${rec.location}", margin, y, boldP)
            y += 18f
            c.drawText("Injured Person: ${rec.injuredPersonName} (${rec.workerRole} · ${rec.companyTeam})", margin, y, bodyP)
            y += 16f
            c.drawText("Injury: ${rec.injuryType}   |   Body Part: ${rec.bodyPart}", margin, y, bodyP)
            y += 16f
            c.drawText("Incident: ${rec.incidentDescription.take(100)}", margin, y, bodyP)
            y += 16f
            c.drawText("Treatment: ${rec.treatmentGiven.take(100)}", margin, y, bodyP)
            y += 16f
            c.drawText("First Aider: ${rec.firstAiderName}   |   Outcome: ${rec.referralOutcome.label}", margin, y, bodyP)
            y += 16f
            c.drawText("Return to Work: ${rec.returnToWorkStatus}   |   Follow-up: ${rec.followUpNotes.ifBlank { "-" }}", margin, y, bodyP)
            y += 22f

            fun drawPhotoGrid(title: String, photoIds: List<String>) {
                if (photoIds.isEmpty()) return
                requestedCount += photoIds.size
                val bmps = photoIds.mapNotNull { pid ->
                    PhotoProcessor.decodeFreshBitmapForPdf(photosById[pid]?.dataBase64)
                }
                if (bmps.isEmpty()) return
                ensureSpace(22f + thumbH + 10f)
                c.drawText("$title (${bmps.size})", margin, y, secP)
                y += 10f
                bmps.chunked(cols).forEach { rowBmps ->
                    ensureSpace(thumbH + 10f)
                    rowBmps.forEachIndexed { idx, bmp ->
                        val left = (margin + idx * (thumbW + gap)).toInt()
                        val box = Rect(left, y.toInt(), left + thumbW, y.toInt() + thumbH)
                        PhotoProcessor.drawBitmapAspectFit(c, bmp, box, photoBg, border)
                        bmp.recycle()
                        embeddedCount++
                    }
                    y += thumbH + 10f
                }
                y += 8f
            }

            drawPhotoGrid("Before First Aid Photos", rec.beforePhotoIds)
            drawPhotoGrid("After First Aid Photos", rec.afterPhotoIds)
            doc.finishPage(page)
        }
        if (pageNum == 0) {
            val emptyPage = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
            emptyPage.canvas.drawText("No First Aid cases recorded.", margin, 80f, boldP)
            doc.finishPage(emptyPage)
        }
        doc.writeTo(outputStream)
        doc.close()
        return com.example.data.excel.ExportPhotoStats(
            recordsExported = records.size,
            photosEmbedded = embeddedCount,
            photosRequested = requestedCount
        )
    }
}
