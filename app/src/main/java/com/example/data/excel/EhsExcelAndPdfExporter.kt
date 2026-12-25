package com.example.data.excel

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.media.PhotoProcessor
import com.example.data.model.EhsObservation
import com.example.data.model.EhsPhoto
import com.example.data.model.GoodPractice
import com.example.data.model.KyCatalog
import com.example.data.model.KyRecord
import com.example.data.model.MergeablePermitRecord
import com.example.data.model.ObservationStatus
import com.example.data.model.SiteProfile
import java.io.OutputStream
import kotlin.math.max

object EhsExcelAndPdfExporter {

    private val OBSERVATION_COL_WIDTHS = listOf(
        8.0,   // A: Sl. No.
        15.0,  // B: Date of Observation
        18.0,  // C: Type of Observation
        24.0,  // D: Open Photo
        30.0,  // E: Observation Description
        18.0,  // F: Category
        18.0,  // G: Area / Location
        18.0,  // H: Subcontractor Name
        20.0,  // I: Resp.
        28.0,  // J: Corrective and Preventive measure
        24.0,  // K: Closing Photo
        15.0,  // L: Compliance date
        16.0,  // M: Status
        20.0,  // N: Observation Reported by
        18.0   // O: Remarks
    )

    private val OBSERVATION_HEADERS = listOf(
        "Sl. No.",
        "Date of Observation",
        "Type of Observation",
        "Open Photo",
        "Observation Description",
        "Category",
        "Area / Location",
        "Subcontractor Name",
        "Resp.",
        "Corrective and Preventive measure",
        "Closing Photo",
        "Compliance date",
        "Status",
        "Observation Reported by",
        "Remarks"
    )

    /**
     * Exact 15-column Tata Micron EHS Observation Register (.xlsx):
     * - Row 1: Merged A1:O1 Light-Blue Site Banner ("Name of the Site: ...")
     * - Row 2: Live Excel Formula KPI Bar (Total Observations, Open, Work in progress, Closed)
     * - Row 3: Bold Centered Wrapped 15-Column Headers (frozen below Row 3)
     * - Row 4+: Full thin-bordered rows with embedded Open Photo (Col D) & Closing Photo (Col K),
     *           multi-photo count badges, and Red / Yellow / Green Status cells (Col M).
     */
    fun writeObservationsXlsx(
        observations: List<EhsObservation>,
        photosById: Map<String, EhsPhoto> = emptyMap(),
        siteProfile: SiteProfile?,
        outputStream: OutputStream
    ): ExportPhotoStats {
        val siteName = siteProfile?.siteName?.ifBlank { siteProfile.companyName }
            ?: siteProfile?.companyName
            ?: "Site"
        val totalCount = observations.size
        val openCount = observations.count { it.statusEnum == ObservationStatus.OPEN }
        val wipCount = observations.count { it.statusEnum == ObservationStatus.WORK_IN_PROGRESS }
        val closedCount = observations.count { it.statusEnum == ObservationStatus.CLOSED }
        val lastDataRow = max(4, 3 + totalCount)

        val xlsxRows = mutableListOf<XlsxRow>()
        val merges = mutableListOf<XlsxMerge>()
        val images = mutableListOf<XlsxEmbeddedImage>()
        var requestedPhotos = 0

        // Row 1: Merged Site Banner (A1:O1)
        xlsxRows.add(
            XlsxRow(
                rowNumber = 1,
                heightPt = 25.0,
                cells = listOf(
                    XlsxCell(0, XlsxCellValue.Text("Name of the Site: $siteName"), XlsxStyle.BANNER_BLUE)
                )
            )
        )
        merges.add(XlsxMerge(1, 0, 1, 14, XlsxStyle.BANNER_BLUE))

        // Row 2: Exact KPI Summary Bar with live formulas + cached values
        xlsxRows.add(
            XlsxRow(
                rowNumber = 2,
                heightPt = 22.0,
                cells = listOf(
                    XlsxCell(0, XlsxCellValue.Text("Total Observations"), XlsxStyle.KPI_PINK),
                    XlsxCell(5, XlsxCellValue.Formula("COUNTA(A4:A$lastDataRow)", totalCount.toDouble()), XlsxStyle.KPI_COUNT),
                    XlsxCell(6, XlsxCellValue.Text("Open"), XlsxStyle.STATUS_OPEN_RED),
                    XlsxCell(7, XlsxCellValue.Formula("""COUNTIF(M4:M$lastDataRow,"Open")""", openCount.toDouble()), XlsxStyle.KPI_COUNT),
                    XlsxCell(8, XlsxCellValue.Text("Work in progress"), XlsxStyle.STATUS_WIP_YELLOW),
                    XlsxCell(10, XlsxCellValue.Formula("""COUNTIF(M4:M$lastDataRow,"Work in progress")""", wipCount.toDouble()), XlsxStyle.KPI_COUNT),
                    XlsxCell(11, XlsxCellValue.Blank, XlsxStyle.KPI_COUNT),
                    XlsxCell(12, XlsxCellValue.Text("Closed"), XlsxStyle.STATUS_CLOSED_GREEN),
                    XlsxCell(13, XlsxCellValue.Formula("""COUNTIF(M4:M$lastDataRow,"Closed")""", closedCount.toDouble()), XlsxStyle.KPI_COUNT)
                )
            )
        )
        merges.add(XlsxMerge(2, 0, 2, 4, XlsxStyle.KPI_PINK))
        merges.add(XlsxMerge(2, 8, 2, 9, XlsxStyle.STATUS_WIP_YELLOW))
        merges.add(XlsxMerge(2, 13, 2, 14, XlsxStyle.KPI_COUNT))

        // Row 3: 15-Column Headers (A3:O3)
        xlsxRows.add(
            XlsxRow(
                rowNumber = 3,
                heightPt = 34.0,
                cells = OBSERVATION_HEADERS.mapIndexed { idx, title ->
                    XlsxCell(idx, XlsxCellValue.Text(title), XlsxStyle.TABLE_HEADER_WHITE)
                }
            )
        )

        // Row 4+: Observation Data Rows (or 1 clean bordered blank row if list is empty)
        if (observations.isEmpty()) {
            xlsxRows.add(
                XlsxRow(
                    rowNumber = 4,
                    heightPt = 40.0,
                    cells = (0..14).map { cIdx ->
                        XlsxCell(cIdx, XlsxCellValue.Blank, XlsxStyle.DATA_CENTER)
                    }
                )
            )
        } else {
            observations.forEachIndexed { idx, o ->
                val excelRow = 4 + idx
                if (o.openPhotoIds.isNotEmpty()) requestedPhotos++
                if (o.closingPhotoIds.isNotEmpty()) requestedPhotos++

                val openBytes = o.openPhotoIds.firstNotNullOfOrNull { pid ->
                    StyledXlsxWriter.decodeBase64Bytes(photosById[pid]?.dataBase64)
                }
                val closingBytes = o.closingPhotoIds.firstNotNullOfOrNull { pid ->
                    StyledXlsxWriter.decodeBase64Bytes(photosById[pid]?.dataBase64)
                }

                val openBadge = when {
                    openBytes != null && o.openPhotoIds.size > 1 ->
                        "+${o.openPhotoIds.size - 1} more photo${if (o.openPhotoIds.size - 1 == 1) "" else "s"}"
                    openBytes == null && o.openPhotoIds.isNotEmpty() ->
                        "${o.openPhotoIds.size} photo(s)"
                    else -> ""
                }
                val closingBadge = when {
                    closingBytes != null && o.closingPhotoIds.size > 1 ->
                        "+${o.closingPhotoIds.size - 1} more photo${if (o.closingPhotoIds.size - 1 == 1) "" else "s"}"
                    closingBytes == null && o.closingPhotoIds.isNotEmpty() ->
                        "${o.closingPhotoIds.size} photo(s)"
                    else -> ""
                }

                val statusLabel = when (o.statusEnum) {
                    ObservationStatus.OPEN -> "Open"
                    ObservationStatus.WORK_IN_PROGRESS -> "Work in progress"
                    ObservationStatus.CLOSED -> "Closed"
                }
                val statusStyle = when (o.statusEnum) {
                    ObservationStatus.OPEN -> XlsxStyle.STATUS_OPEN_RED
                    ObservationStatus.WORK_IN_PROGRESS -> XlsxStyle.STATUS_WIP_YELLOW
                    ObservationStatus.CLOSED -> XlsxStyle.STATUS_CLOSED_GREEN
                }

                val textForHeight = listOf(
                    (idx + 1).toString(),
                    o.displayObservationDate,
                    o.typeEnum.displayLabel,
                    openBadge,
                    o.description,
                    o.category,
                    o.areaLocation,
                    o.subcontractorName,
                    o.responsiblePerson,
                    o.correctiveMeasure,
                    closingBadge,
                    o.displayComplianceDate,
                    statusLabel,
                    o.reportedBy,
                    o.remarks
                )
                val baseHeight = StyledXlsxWriter.estimateRowHeightPt(
                    texts = textForHeight,
                    colWidths = OBSERVATION_COL_WIDTHS,
                    minHeightPt = 32.0,
                    maxHeightPt = 160.0
                )
                val rowHeight = if (openBytes != null || closingBytes != null) {
                    max(baseHeight, 114.0)
                } else {
                    baseHeight
                }

                val cells = listOf(
                    XlsxCell(0, XlsxCellValue.Integer((idx + 1).toLong()), XlsxStyle.DATA_CENTER),
                    XlsxCell(1, XlsxCellValue.Text(o.displayObservationDate), XlsxStyle.DATA_CENTER),
                    XlsxCell(2, XlsxCellValue.Text(o.typeEnum.displayLabel), XlsxStyle.DATA_CENTER),
                    XlsxCell(3, if (openBadge.isBlank()) XlsxCellValue.Blank else XlsxCellValue.Text(openBadge), XlsxStyle.PHOTO_CELL),
                    XlsxCell(4, XlsxCellValue.Text(o.description), XlsxStyle.DATA_LEFT),
                    XlsxCell(5, XlsxCellValue.Text(o.category), XlsxStyle.DATA_CENTER),
                    XlsxCell(6, XlsxCellValue.Text(o.areaLocation), XlsxStyle.DATA_CENTER),
                    XlsxCell(7, XlsxCellValue.Text(o.subcontractorName), XlsxStyle.DATA_CENTER),
                    XlsxCell(8, XlsxCellValue.Text(o.responsiblePerson), XlsxStyle.DATA_CENTER),
                    XlsxCell(9, XlsxCellValue.Text(o.correctiveMeasure), XlsxStyle.DATA_LEFT),
                    XlsxCell(10, if (closingBadge.isBlank()) XlsxCellValue.Blank else XlsxCellValue.Text(closingBadge), XlsxStyle.PHOTO_CELL),
                    XlsxCell(11, XlsxCellValue.Text(o.displayComplianceDate), XlsxStyle.DATA_CENTER),
                    XlsxCell(12, XlsxCellValue.Text(statusLabel), statusStyle),
                    XlsxCell(13, XlsxCellValue.Text(o.reportedBy), XlsxStyle.DATA_CENTER),
                    XlsxCell(14, XlsxCellValue.Text(o.remarks), XlsxStyle.DATA_LEFT)
                )
                xlsxRows.add(XlsxRow(excelRow, rowHeight, cells))

                if (openBytes != null && openBytes.isNotEmpty()) {
                    val dims = StyledXlsxWriter.readImageDimensionsPx(openBytes)
                    images.add(
                        XlsxEmbeddedImage(
                            rowNumber = excelRow,
                            colIndex = 3,
                            colWidthChars = OBSERVATION_COL_WIDTHS[3],
                            rowHeightPt = rowHeight,
                            jpegBytes = openBytes,
                            reserveBottomLabelPt = if (openBadge.isNotBlank()) 16.0 else 0.0,
                            imageWidthPx = dims?.first ?: 0,
                            imageHeightPx = dims?.second ?: 0
                        )
                    )
                }
                if (closingBytes != null && closingBytes.isNotEmpty()) {
                    val dims = StyledXlsxWriter.readImageDimensionsPx(closingBytes)
                    images.add(
                        XlsxEmbeddedImage(
                            rowNumber = excelRow,
                            colIndex = 10,
                            colWidthChars = OBSERVATION_COL_WIDTHS[10],
                            rowHeightPt = rowHeight,
                            jpegBytes = closingBytes,
                            reserveBottomLabelPt = if (closingBadge.isNotBlank()) 16.0 else 0.0,
                            imageWidthPx = dims?.first ?: 0,
                            imageHeightPx = dims?.second ?: 0
                        )
                    )
                }
            }
        }

        StyledXlsxWriter.writeWorkbook(
            sheetTitle = "Observations",
            colWidths = OBSERVATION_COL_WIDTHS,
            rows = xlsxRows,
            merges = merges,
            images = images,
            freezeHeaderRows = 3,
            outputStream = outputStream
        )
        return ExportPhotoStats(
            recordsExported = observations.size,
            photosEmbedded = images.size,
            photosRequested = requestedPhotos
        )
    }

    fun writeGoodPracticesXlsx(
        practices: List<GoodPractice>,
        photosById: Map<String, EhsPhoto> = emptyMap(),
        siteProfile: SiteProfile?,
        outputStream: OutputStream
    ): ExportPhotoStats {
        val headers = listOf(
            "Sl. No.", "Date", "Photo", "Good Practice Description",
            "Observed By", "Submitted By", "Remarks"
        )
        val colWidths = listOf(10.0, 14.0, 24.0, 34.0, 20.0, 20.0, 22.0)
        val photoMapByRow = mutableMapOf<Int, ByteArray>()
        var requested = 0

        val rows = practices.mapIndexed { idx, g ->
            if (g.photoIds.isNotEmpty()) requested++
            val primaryBytes = g.photoIds.firstNotNullOfOrNull { pid ->
                StyledXlsxWriter.decodeBase64Bytes(photosById[pid]?.dataBase64)
            }
            if (primaryBytes != null && primaryBytes.isNotEmpty()) {
                photoMapByRow[idx] = primaryBytes
            }
            val photoBadge = when {
                primaryBytes != null && g.photoIds.size > 1 ->
                    "+${g.photoIds.size - 1} more photo${if (g.photoIds.size - 1 == 1) "" else "s"}"
                primaryBytes == null && g.photoIds.isNotEmpty() -> "${g.photoIds.size} photo(s)"
                else -> ""
            }
            listOf(
                (idx + 1).toString(),
                g.displayDate,
                photoBadge,
                g.description,
                g.observedBy,
                g.submittedByName,
                g.remarks
            )
        }

        val siteName = siteProfile?.siteName?.ifBlank { siteProfile.companyName }
            ?: siteProfile?.companyName
            ?: "SENTRIX"

        val embedded = StyledXlsxWriter.writeStandardRegister(
            sheetTitle = "Good Practices",
            siteBannerText = "Name of the Site: $siteName — Safety Good Practices Register",
            subtitleText = siteProfile?.headerSubtitle.orEmpty(),
            headers = headers,
            colWidths = colWidths,
            rows = rows,
            centeredCols = setOf(0, 1, 4, 5),
            numericCols = setOf(0),
            photoColIndex = 2,
            photoBytesByRow = photoMapByRow,
            outputStream = outputStream
        )
        return ExportPhotoStats(
            recordsExported = practices.size,
            photosEmbedded = embedded,
            photosRequested = requested
        )
    }

    private fun wrapTextLines(text: String, paint: Paint, maxWidth: Float, maxLines: Int = 4): List<String> {
        val clean = text.trim()
        if (clean.isEmpty()) return listOf("-")
        val words = clean.split(Regex("\\s+"))
        val lines = mutableListOf<String>()
        var current = ""
        for (w in words) {
            val candidate = if (current.isEmpty()) w else "$current $w"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                if (current.isNotEmpty()) lines.add(current)
                current = w
                if (lines.size >= maxLines) break
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) lines.add(current)
        return lines.ifEmpty { listOf(clean.take(80)) }
    }

    /**
     * Branded Observations PDF embedding ALL attached photos (up to 6 Open + 6 Closing per observation)
     * in aspect-ratio-fitted, framed, labeled 3-column grids with automatic multi-page pagination.
     */
    fun writeObservationsPdf(
        observations: List<EhsObservation>,
        photosById: Map<String, EhsPhoto>,
        siteProfile: SiteProfile?,
        outputStream: OutputStream
    ): ExportPhotoStats {
        val doc = PdfDocument()
        val pageW = 595
        val pageH = 842
        val margin = 30f
        val contentW = pageW - margin * 2f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 13.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(220, 245, 235); textSize = 9f }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 28, 24); textSize = 10f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sectionLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(4, 78, 57); textSize = 9f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(42, 52, 48); textSize = 8.8f }
        val headerBg = Paint().apply { color = Color.rgb(4, 78, 57) }
        val cardBg = Paint().apply { color = Color.rgb(252, 250, 246) }
        val photoBg = Paint().apply { color = Color.rgb(245, 244, 240) }
        val cardBorder = Paint().apply { color = Color.rgb(200, 195, 185); style = Paint.Style.STROKE; strokeWidth = 0.9f }
        val photoBorder = Paint().apply { color = Color.rgb(160, 160, 155); style = Paint.Style.STROKE; strokeWidth = 0.8f }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
        var canvas = page.canvas

        fun drawPageHeader() {
            canvas.drawRect(0f, 0f, pageW.toFloat(), 56f, headerBg)
            canvas.drawText(
                "${siteProfile?.companyName ?: "SENTRIX"} — EHS Observation Register",
                margin, 24f, titlePaint
            )
            canvas.drawText(
                "${siteProfile?.siteName.orEmpty().ifBlank { siteProfile?.headerSubtitle.orEmpty() }}  |  Total: ${observations.size}  |  Page $pageNum",
                margin, 42f, subPaint
            )
        }

        var y = 70f
        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > pageH - 28f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                canvas = page.canvas
                drawPageHeader()
                y = 70f
            }
        }

        drawPageHeader()
        var embeddedCount = 0
        var requestedCount = 0

        val photoCols = 3
        val photoGap = 10f
        val thumbW = ((contentW - 16f - photoGap * (photoCols - 1)) / photoCols).toInt()
        val thumbH = 112

        fun drawPhotoSection(sectionTitle: String, photoIds: List<String>) {
            if (photoIds.isEmpty()) return
            requestedCount += photoIds.size
            val decoded = photoIds.mapNotNull { pid ->
                PhotoProcessor.decodeFreshBitmapForPdf(photosById[pid]?.dataBase64)
            }
            if (decoded.isEmpty()) return

            ensureSpace(22f + thumbH + 10f)
            canvas.drawText("$sectionTitle (${decoded.size})", margin + 8f, y + 11f, sectionLabelPaint)
            y += 17f

            decoded.chunked(photoCols).forEach { rowBitmaps ->
                ensureSpace(thumbH + 10f)
                rowBitmaps.forEachIndexed { colIdx, bmp ->
                    val left = (margin + 8f + colIdx * (thumbW + photoGap)).toInt()
                    val top = y.toInt()
                    val box = Rect(left, top, left + thumbW, top + thumbH)
                    PhotoProcessor.drawBitmapAspectFit(canvas, bmp, box, photoBg, photoBorder)
                    bmp.recycle()
                    embeddedCount++
                }
                y += thumbH + 8f
            }
            y += 4f
        }

        if (observations.isEmpty()) {
            canvas.drawText("No observations recorded.", margin, y + 18f, boldPaint)
        } else {
            observations.forEach { obs ->
                val descLines = wrapTextLines("Finding: ${obs.description}", bodyPaint, contentW - 16f, maxLines = 3)
                val actionLines = wrapTextLines(
                    "Corrective Action: ${obs.correctiveMeasure.ifBlank { "-" }}",
                    bodyPaint, contentW - 16f, maxLines = 2
                )
                val metaHeight = 56f + (descLines.size + actionLines.size) * 12.5f
                ensureSpace(metaHeight + 24f)

                val cardTop = y
                canvas.drawRect(margin, cardTop, pageW - margin, cardTop + metaHeight, cardBg)
                canvas.drawRect(margin, cardTop, pageW - margin, cardTop + metaHeight, cardBorder)

                val statusColor = when (obs.statusEnum) {
                    ObservationStatus.OPEN -> Color.rgb(210, 30, 30)
                    ObservationStatus.WORK_IN_PROGRESS -> Color.rgb(200, 140, 0)
                    ObservationStatus.CLOSED -> Color.rgb(18, 130, 58)
                }
                val statusPillPaint = Paint().apply { color = statusColor }
                val statusTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = 8.2f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }

                var ty = cardTop + 15f
                canvas.drawText(
                    "${obs.formattedSerial}  ·  ${obs.typeEnum.displayLabel}  ·  ${obs.displayObservationDate}",
                    margin + 8f, ty, boldPaint
                )
                val stLabel = obs.statusEnum.displayLabel
                val stW = statusTextPaint.measureText(stLabel) + 14f
                canvas.drawRect(pageW - margin - stW - 8f, cardTop + 5f, pageW - margin - 8f, cardTop + 19f, statusPillPaint)
                canvas.drawText(stLabel, pageW - margin - stW - 1f, cardTop + 15f, statusTextPaint)

                ty += 14f
                canvas.drawText(
                    "Category: ${obs.category}  |  Area: ${obs.areaLocation}  |  Subcontractor: ${obs.subcontractorName.ifBlank { "-" }}",
                    margin + 8f, ty, bodyPaint
                )
                ty += 13f
                descLines.forEach { line ->
                    canvas.drawText(line, margin + 8f, ty, bodyPaint)
                    ty += 12.5f
                }
                actionLines.forEach { line ->
                    canvas.drawText(line, margin + 8f, ty, bodyPaint)
                    ty += 12.5f
                }
                canvas.drawText(
                    "Resp: ${obs.responsiblePerson.ifBlank { "-" }}  |  Reported by: ${obs.reportedBy}  |  Compliance: ${obs.displayComplianceDate}",
                    margin + 8f, ty + 2f, bodyPaint
                )
                y = cardTop + metaHeight + 6f

                drawPhotoSection("Open Photos", obs.openPhotoIds.take(6))
                drawPhotoSection("Closing Photos", obs.closingPhotoIds.take(6))
                y += 8f
            }
        }

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
        return ExportPhotoStats(
            recordsExported = observations.size,
            photosEmbedded = embeddedCount,
            photosRequested = requestedCount
        )
    }

    /**
     * Branded Good Practices PDF embedding ALL attached photos (up to 6 per record) in aspect-fit grids.
     */
    fun writeGoodPracticesPdf(
        practices: List<GoodPractice>,
        photosById: Map<String, EhsPhoto>,
        siteProfile: SiteProfile?,
        outputStream: OutputStream
    ): ExportPhotoStats {
        val doc = PdfDocument()
        val pageW = 595
        val pageH = 842
        val margin = 30f
        val contentW = pageW - margin * 2f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 13.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(220, 245, 235); textSize = 9f }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(4, 78, 57); textSize = 10.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(40, 50, 46); textSize = 9f }
        val headerBg = Paint().apply { color = Color.rgb(4, 78, 57) }
        val cardBg = Paint().apply { color = Color.rgb(246, 252, 248) }
        val photoBg = Paint().apply { color = Color.rgb(245, 244, 240) }
        val cardBorder = Paint().apply { color = Color.rgb(185, 212, 198); style = Paint.Style.STROKE; strokeWidth = 0.9f }
        val photoBorder = Paint().apply { color = Color.rgb(155, 165, 160); style = Paint.Style.STROKE; strokeWidth = 0.8f }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
        var canvas = page.canvas

        fun drawHeader() {
            canvas.drawRect(0f, 0f, pageW.toFloat(), 56f, headerBg)
            canvas.drawText(
                "${siteProfile?.companyName ?: "SENTRIX"} — Safety Good Practices Report",
                margin, 24f, titlePaint
            )
            canvas.drawText(
                "${siteProfile?.siteName.orEmpty().ifBlank { siteProfile?.headerSubtitle.orEmpty() }}  |  Total: ${practices.size}  |  Page $pageNum",
                margin, 42f, subPaint
            )
        }

        var y = 70f
        fun ensureSpace(needed: Float) {
            if (y + needed > pageH - 28f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                canvas = page.canvas
                drawHeader()
                y = 70f
            }
        }

        drawHeader()
        var embeddedCount = 0
        var requestedCount = 0
        val cols = 3
        val gap = 10f
        val thumbW = ((contentW - 16f - gap * (cols - 1)) / cols).toInt()
        val thumbH = 116

        if (practices.isEmpty()) {
            canvas.drawText("No good practices recorded.", margin, y + 18f, boldPaint)
        } else {
            practices.forEach { gp ->
                val descLines = wrapTextLines(gp.description, bodyPaint, contentW - 16f, maxLines = 4)
                val metaH = 48f + descLines.size * 13f
                ensureSpace(metaH + 20f)
                val cardTop = y
                canvas.drawRect(margin, cardTop, pageW - margin, cardTop + metaH, cardBg)
                canvas.drawRect(margin, cardTop, pageW - margin, cardTop + metaH, cardBorder)

                var ty = cardTop + 16f
                canvas.drawText("${gp.formattedSerial}  ·  ${gp.displayDate}", margin + 8f, ty, boldPaint)
                ty += 14f
                descLines.forEach { line ->
                    canvas.drawText(line, margin + 8f, ty, bodyPaint)
                    ty += 13f
                }
                canvas.drawText(
                    "Observed by: ${gp.observedBy}  |  Submitted by: ${gp.submittedByName}  |  Remarks: ${gp.remarks.ifBlank { "-" }}",
                    margin + 8f, ty + 2f, bodyPaint
                )
                y = cardTop + metaH + 8f

                if (gp.photoIds.isNotEmpty()) {
                    requestedCount += gp.photoIds.size
                    val bitmaps = gp.photoIds.mapNotNull { pid ->
                        PhotoProcessor.decodeFreshBitmapForPdf(photosById[pid]?.dataBase64)
                    }
                    bitmaps.chunked(cols).forEach { rowBmps ->
                        ensureSpace(thumbH + 10f)
                        rowBmps.forEachIndexed { idx, bmp ->
                            val left = (margin + 8f + idx * (thumbW + gap)).toInt()
                            val box = Rect(left, y.toInt(), left + thumbW, y.toInt() + thumbH)
                            PhotoProcessor.drawBitmapAspectFit(canvas, bmp, box, photoBg, photoBorder)
                            bmp.recycle()
                            embeddedCount++
                        }
                        y += thumbH + 8f
                    }
                }
                y += 10f
            }
        }

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
        return ExportPhotoStats(
            recordsExported = practices.size,
            photosEmbedded = embeddedCount,
            photosRequested = requestedCount
        )
    }

    fun writeMergedPermitsPdf(
        records: List<MergeablePermitRecord>,
        photosById: Map<String, EhsPhoto>,
        siteProfile: SiteProfile?,
        outputStream: OutputStream
    ): ExportPhotoStats {
        val doc = PdfDocument()
        val pageW = 595
        val pageH = 842
        val margin = 30f
        val headerBg = Paint().apply { color = Color.rgb(4, 78, 57) }
        val photoBg = Paint().apply { color = Color.rgb(245, 244, 240) }
        val photoBorder = Paint().apply { color = Color.rgb(160, 165, 160); style = Paint.Style.STROKE; strokeWidth = 0.8f }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 14f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(225, 245, 235); textSize = 9.5f }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 28, 24); textSize = 11f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(50, 60, 56); textSize = 9.5f }

        var pageNum = 0
        var embeddedCount = 0
        var requestedCount = 0

        records.sortedWith(compareBy<MergeablePermitRecord> { it.module.mergeOrder }.thenBy { it.serialNumber })
            .forEach { rec ->
                requestedCount += rec.photoIds.size
                val decoded = rec.photoIds.mapNotNull { pid ->
                    PhotoProcessor.decodeFreshBitmapForPdf(photosById[pid]?.dataBase64)
                }
                val photoPages = if (decoded.isEmpty()) listOf(emptyList()) else decoded.chunked(6)

                photoPages.forEachIndexed { chunkIdx, pagePhotos ->
                    pageNum++
                    val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                    val c = page.canvas
                    c.drawRect(0f, 0f, pageW.toFloat(), 58f, headerBg)
                    c.drawText("${siteProfile?.companyName ?: "SENTRIX"} — ${rec.module.displayTitle}", margin, 26f, titlePaint)
                    val contLabel = if (chunkIdx > 0) " (Photos cont.)" else ""
                    c.drawText("${siteProfile?.headerSubtitle.orEmpty()}  |  ${rec.formattedSerial}$contLabel  |  Page $pageNum", margin, 44f, subPaint)

                    var y = 78f
                    c.drawText("Serial: ${rec.formattedSerial}   |   Date: ${rec.date}", margin, y, boldPaint)
                    y += 17f
                    c.drawText("Location: ${rec.location}   |   Submitted By: ${rec.submittedByName}", margin, y, bodyPaint)
                    y += 17f
                    c.drawText("Details: ${rec.summary.take(100)}", margin, y, bodyPaint)
                    y += 20f

                    var col = 0
                    pagePhotos.forEach { bmp ->
                        val x = margin + col * 270f
                        val box = Rect(x.toInt(), y.toInt(), (x + 260).toInt(), (y + 196).toInt())
                        PhotoProcessor.drawBitmapAspectFit(c, bmp, box, photoBg, photoBorder)
                        bmp.recycle()
                        embeddedCount++
                        col++
                        if (col == 2) {
                            col = 0
                            y += 208f
                        }
                    }
                    doc.finishPage(page)
                }
            }

        if (pageNum == 0) {
            val emptyPage = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
            emptyPage.canvas.drawText("No records selected for PDF merge.", margin, 80f, boldPaint)
            doc.finishPage(emptyPage)
        }
        doc.writeTo(outputStream)
        doc.close()
        return ExportPhotoStats(
            recordsExported = records.size,
            photosEmbedded = embeddedCount,
            photosRequested = requestedCount
        )
    }

    fun writeKySheetPdf(
        record: KyRecord,
        siteProfile: SiteProfile?,
        outputStream: OutputStream
    ) {
        val doc = PdfDocument()
        val pageW = 595
        val pageH = 842
        val margin = 28f
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        val c = page.canvas

        val headerBg = Paint().apply { color = Color.rgb(4, 78, 57) }
        val bannerBg = Paint().apply { color = Color.rgb(245, 240, 232) }
        val stopBg = Paint().apply { color = Color.rgb(254, 226, 226) }
        val border = Paint().apply { color = Color.rgb(180, 175, 165); style = Paint.Style.STROKE; strokeWidth = 0.8f }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 13f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(225, 245, 235); textSize = 9f }
        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(4, 78, 57); textSize = 10f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(25, 32, 28); textSize = 8.4f }
        val redBold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(185, 28, 28); textSize = 8.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }

        c.drawRect(0f, 0f, pageW.toFloat(), 52f, headerBg)
        c.drawText("K.Y. / PRE-WORK HAZARD ASSESSMENT SHEET", margin, 24f, whiteBold)
        c.drawText("${siteProfile?.companyName ?: "SENTRIX"} · ${siteProfile?.siteName.orEmpty()}  |  ${record.formattedSerial}", margin, 40f, whiteSub)

        var y = 66f
        c.drawText("1. BASIC INFORMATION", margin, y, secPaint)
        y += 6f
        c.drawRect(margin, y, pageW - margin, y + 52f, bannerBg)
        c.drawRect(margin, y, pageW - margin, y + 52f, border)
        c.drawText("Date: ${record.displayDate}   |   Project: ${record.project.take(36)}   |   Permit No: ${record.permitNo}", margin + 6f, y + 14f, bodyPaint)
        c.drawText("Work Activity: ${record.workActivity.take(56)}   |   Location: ${record.location.take(28)}", margin + 6f, y + 29f, bodyPaint)
        c.drawText("Company/Team: ${record.companyTeam.take(34)}   |   Workers: ${record.workerCount}   |   Supervisor: ${record.supervisor}", margin + 6f, y + 44f, bodyPaint)

        y += 66f
        c.drawText("2. WORK AREA READINESS CHECK (Yes / No / N/A)", margin, y, secPaint)
        y += 8f
        val content = record.content
        KyCatalog.readinessItems.forEachIndexed { idx, label ->
            val ans = content.readinessAnswers.getOrNull(idx)?.label ?: "N/A"
            val rowH = 16f
            c.drawRect(margin, y, pageW - margin, y + rowH, border)
            c.drawText("${idx + 1}. $label", margin + 6f, y + 11f, bodyPaint)
            c.drawText("[$ans]", pageW - margin - 38f, y + 11f, if (ans == "No") redBold else bodyPaint)
            y += rowH
        }

        y += 10f
        c.drawRect(margin, y, pageW - margin, y + 28f, stopBg)
        c.drawRect(margin, y, pageW - margin, y + 28f, border)
        c.drawText(
            "3. STOP WORK CONDITIONS: Any 'No' Found -> Stop Work > Correct Conditions > Re-check > Reassess/TBM > Supervisor Confirm > Resume.",
            margin + 6f, y + 17f, redBold
        )

        y += 42f
        c.drawText("4. TODAY'S K.Y. POINTS (HAZARDS & SAFETY MEASURES)", margin, y, secPaint)
        y += 8f
        content.kyPoints.take(4).forEachIndexed { idx, pt ->
            c.drawRect(margin, y, pageW - margin, y + 20f, border)
            c.drawText("${idx + 1}) Hazard: ${pt.hazard.take(44)}  |  Measure: ${pt.safetyMeasure.take(48)}", margin + 6f, y + 13f, bodyPaint)
            y += 20f
        }

        y += 14f
        c.drawText("5. WORKERS ATTENDING THIS K.Y.", margin, y, secPaint)
        y += 8f
        val activeWorkers = content.workers.mapIndexedNotNull { i, w -> if (w.isNotBlank()) "${i + 1}. $w" else null }
        c.drawText(activeWorkers.joinToString("   ").ifBlank { "No attendee names recorded." }.take(120), margin + 4f, y + 10f, bodyPaint)

        y += 26f
        c.drawText("6. CHECK / APPROVAL", margin, y, secPaint)
        y += 8f
        content.approvals.take(3).forEach { ap ->
            c.drawRect(margin, y, pageW - margin, y + 18f, border)
            c.drawText("${ap.role}: ${ap.name} (${ap.company})  |  Sign: ${ap.signature}  |  ${ap.dateTime}", margin + 6f, y + 12f, bodyPaint)
            y += 18f
        }

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun writeSimpleTableXlsx(
        sheetTitle: String,
        bannerTitle: String,
        bannerSub: String,
        headers: List<String>,
        rows: List<List<String>>,
        outputStream: OutputStream
    ) {
        val autoWidths = headers.mapIndexed { idx, h ->
            val maxDataLen = rows.maxOfOrNull { it.getOrElse(idx) { "" }.length } ?: 0
            max(h.length + 5, minOf(maxDataLen + 4, 30)).coerceIn(11, 30).toDouble()
        }
        StyledXlsxWriter.writeStandardRegister(
            sheetTitle = sheetTitle,
            siteBannerText = bannerTitle,
            subtitleText = bannerSub,
            headers = headers,
            colWidths = autoWidths,
            rows = rows,
            centeredCols = setOf(0, 1),
            outputStream = outputStream
        )
    }
}
