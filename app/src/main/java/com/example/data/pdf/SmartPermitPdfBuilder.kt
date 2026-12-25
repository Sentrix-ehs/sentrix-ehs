package com.example.data.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.excel.ExportPhotoStats
import com.example.data.media.PhotoProcessor
import com.example.data.model.EhsPhoto
import com.example.data.model.MergeablePermitRecord
import com.example.data.model.SiteProfile
import java.io.OutputStream

/**
 * Smart auto-orienting, gap-free PDF pack generator for TBT, Work Permit, and Checklist sheets.
 *
 * Geometry guarantees upright, high-fill aspect ratios with zero awkward whitespace:
 * - 1 Portrait photo  -> Portrait A4 (595x842) full-fit
 * - 2 Portrait photos -> Landscape A4 (842x595) side-by-side (each slot ~0.82:1)
 * - 3-4 Portrait      -> Portrait A4 (595x842) crisp 2x2 grid
 * - 1 Landscape photo -> Landscape A4 (842x595) full-fit
 * - 2 Landscape       -> Portrait A4 (595x842) stacked top/bottom (each slot ~1.72:1)
 * - 3-4 Landscape     -> Landscape A4 (842x595) crisp 2x2 grid
 * Small 0-1 photo records of matching orientation automatically share a page cleanly.
 */
object SmartPermitPdfBuilder {

    private const val A4_PORTRAIT_W = 595
    private const val A4_PORTRAIT_H = 842
    private const val A4_LANDSCAPE_W = 842
    private const val A4_LANDSCAPE_H = 595

    private data class DecodedRecordPhoto(
        val record: MergeablePermitRecord,
        val bitmap: Bitmap,
        val isLandscape: Boolean,
        val indexInRecord: Int,
        val totalInRecord: Int
    )

    private sealed class PdfPagePlan {
        abstract val isLandscapePage: Boolean

        data class PairedSingleSlots(
            override val isLandscapePage: Boolean,
            val stackVertically: Boolean,
            val items: List<SlotItem>
        ) : PdfPagePlan()

        data class MultiPhotoGrid(
            override val isLandscapePage: Boolean,
            val record: MergeablePermitRecord,
            val photos: List<DecodedRecordPhoto>,
            val isContinuation: Boolean
        ) : PdfPagePlan()

        data class TextOnlyBundle(
            val records: List<MergeablePermitRecord>
        ) : PdfPagePlan() {
            override val isLandscapePage: Boolean = false
        }
    }

    private data class SlotItem(
        val record: MergeablePermitRecord,
        val photo: DecodedRecordPhoto?
    )

    fun writeMergedPermitsPdf(
        records: List<MergeablePermitRecord>,
        photosById: Map<String, EhsPhoto>,
        siteProfile: SiteProfile?,
        outputStream: OutputStream
    ): ExportPhotoStats {
        val sorted = records.sortedWith(
            compareBy<MergeablePermitRecord> { it.date }
                .thenBy { it.module.mergeOrder }
                .thenBy { it.serialNumber }
        )

        var requestedCount = 0
        val portraitSingles = mutableListOf<SlotItem>()
        val landscapeSingles = mutableListOf<SlotItem>()
        val textOnlyRecords = mutableListOf<MergeablePermitRecord>()
        val multiRecordPages = mutableListOf<PdfPagePlan>()

        sorted.forEach { rec ->
            requestedCount += rec.photoIds.size
            val decodedBitmaps = rec.photoIds.mapNotNull { pid ->
                PhotoProcessor.decodeFreshBitmapForPdf(photosById[pid]?.dataBase64)
            }
            val total = decodedBitmaps.size
            when {
                total == 0 -> textOnlyRecords.add(rec)
                total == 1 -> {
                    val bmp = decodedBitmaps.first()
                    val landscape = bmp.width >= bmp.height
                    val item = SlotItem(
                        record = rec,
                        photo = DecodedRecordPhoto(rec, bmp, landscape, 1, 1)
                    )
                    if (landscape) landscapeSingles.add(item) else portraitSingles.add(item)
                }
                else -> {
                    val wrapped = decodedBitmaps.mapIndexed { idx, bmp ->
                        DecodedRecordPhoto(
                            record = rec,
                            bitmap = bmp,
                            isLandscape = bmp.width >= bmp.height,
                            indexInRecord = idx + 1,
                            totalInRecord = total
                        )
                    }
                    val portraits = wrapped.filter { !it.isLandscape }
                    val landscapes = wrapped.filter { it.isLandscape }
                    var firstChunk = true

                    fun queueOriented(list: List<DecodedRecordPhoto>, isLand: Boolean) {
                        list.chunked(4).forEach { chunk ->
                            val pageLandscape = when (chunk.size) {
                                1 -> isLand
                                2 -> !isLand // 2 portraits -> Landscape side-by-side; 2 landscapes -> Portrait stacked!
                                else -> isLand // 3-4 match their orientation in a crisp 2x2 grid
                            }
                            multiRecordPages.add(
                                PdfPagePlan.MultiPhotoGrid(
                                    isLandscapePage = pageLandscape,
                                    record = rec,
                                    photos = chunk,
                                    isContinuation = !firstChunk
                                )
                            )
                            firstChunk = false
                        }
                    }

                    // Keep portrait & landscape chunks on matching auto-oriented pages
                    queueOriented(portraits, isLand = false)
                    queueOriented(landscapes, isLand = true)
                }
            }
        }

        val allPlans = mutableListOf<PdfPagePlan>()

        // Pack 1-photo portrait records 2-per-page side-by-side on Landscape A4 (or single on Portrait A4)
        portraitSingles.chunked(2).forEach { pair ->
            if (pair.size == 1) {
                allPlans.add(
                    PdfPagePlan.PairedSingleSlots(
                        isLandscapePage = false,
                        stackVertically = false,
                        items = pair
                    )
                )
            } else {
                allPlans.add(
                    PdfPagePlan.PairedSingleSlots(
                        isLandscapePage = true,
                        stackVertically = false,
                        items = pair
                    )
                )
            }
        }

        // Pack 1-photo landscape records 2-per-page stacked on Portrait A4 (or single on Landscape A4)
        landscapeSingles.chunked(2).forEach { pair ->
            if (pair.size == 1) {
                allPlans.add(
                    PdfPagePlan.PairedSingleSlots(
                        isLandscapePage = true,
                        stackVertically = false,
                        items = pair
                    )
                )
            } else {
                allPlans.add(
                    PdfPagePlan.PairedSingleSlots(
                        isLandscapePage = false,
                        stackVertically = true,
                        items = pair
                    )
                )
            }
        }

        allPlans.addAll(multiRecordPages)

        // Pack text-only records tightly (up to 6 per Portrait A4 page)
        textOnlyRecords.chunked(6).forEach { bundle ->
            allPlans.add(PdfPagePlan.TextOnlyBundle(bundle))
        }

        val doc = PdfDocument()
        val margin = 24f
        val headerH = 48f
        val footerReserve = 26f
        val gap = 10f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SentrixPdfBranding.ICE_SUBTITLE
            textSize = 8.5f
        }
        val cardTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SentrixPdfBranding.NAVY_PRIMARY
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cardMetaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SentrixPdfBranding.BODY_INK
            textSize = 8.2f
        }
        val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SentrixPdfBranding.MUTED_INK
            textSize = 7.5f
        }
        val stripBg = Paint().apply { color = SentrixPdfBranding.ICE_TABLE_HEADER }
        val photoBg = Paint().apply { color = Color.rgb(248, 250, 252) }
        val borderPaint = Paint().apply {
            color = SentrixPdfBranding.COOL_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val accentBarPaint = Paint().apply { color = SentrixPdfBranding.ELECTRIC_BLUE }

        val totalPages = allPlans.size.coerceAtLeast(1)
        var embeddedCount = 0

        if (allPlans.isEmpty()) {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(A4_PORTRAIT_W, A4_PORTRAIT_H, 1).create())
            val c = page.canvas
            SentrixPdfBranding.drawHeader(
                c, A4_PORTRAIT_W.toFloat(), headerH,
                "${siteProfile?.companyName ?: "SENTRIX"} — Permits, TBTs & Checklists",
                "No records selected for export", margin, titlePaint, subPaint
            )
            c.drawText("Select one or more TBT, Permit, or Checklist records to export.", margin, 86f, cardTitlePaint)
            SentrixPdfBranding.drawFooter(c, A4_PORTRAIT_W.toFloat(), A4_PORTRAIT_H.toFloat(), margin, 1, 1)
            doc.finishPage(page)
        } else {
            allPlans.forEachIndexed { pageIdx, plan ->
                val pageNum = pageIdx + 1
                val pageW = if (plan.isLandscapePage) A4_LANDSCAPE_W else A4_PORTRAIT_W
                val pageH = if (plan.isLandscapePage) A4_LANDSCAPE_H else A4_PORTRAIT_H
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                val c = page.canvas

                val contentTop = headerH + 8f
                val contentBottom = pageH - footerReserve
                val availW = pageW - margin * 2f
                val availH = contentBottom - contentTop

                val headerSubtitle = when (plan) {
                    is PdfPagePlan.PairedSingleSlots -> {
                        val dates = plan.items.map { it.record.date }.distinct().joinToString(", ")
                        "${siteProfile?.siteName.orEmpty()}  |  Dates: $dates  |  Auto-Aligned Pack"
                    }
                    is PdfPagePlan.MultiPhotoGrid -> {
                        val cont = if (plan.isContinuation) " (cont.)" else ""
                        "${siteProfile?.siteName.orEmpty()}  |  ${plan.record.formattedSerial}$cont  |  ${plan.record.date}"
                    }
                    is PdfPagePlan.TextOnlyBundle -> {
                        val dates = plan.records.map { it.date }.distinct().joinToString(", ")
                        "${siteProfile?.siteName.orEmpty()}  |  Summary Register  |  $dates"
                    }
                }

                val headerTitle = when (plan) {
                    is PdfPagePlan.MultiPhotoGrid ->
                        "${siteProfile?.companyName ?: "SENTRIX"} — ${plan.record.module.displayTitle}"
                    else ->
                        "${siteProfile?.companyName ?: "SENTRIX"} — Permits, TBTs & Checklists"
                }

                SentrixPdfBranding.drawHeader(
                    canvas = c,
                    pageWidth = pageW.toFloat(),
                    headerHeight = headerH,
                    title = headerTitle,
                    subtitle = headerSubtitle,
                    margin = margin,
                    titlePaint = titlePaint,
                    subtitlePaint = subPaint
                )
                SentrixPdfBranding.drawFooter(c, pageW.toFloat(), pageH.toFloat(), margin, pageNum, totalPages)

                when (plan) {
                    is PdfPagePlan.PairedSingleSlots -> {
                        if (plan.items.size == 1) {
                            val item = plan.items.first()
                            drawRecordCardWithPhoto(
                                c, item.record, item.photo,
                                RectF(margin, contentTop, margin + availW, contentTop + availH),
                                stripBg, accentBarPaint, photoBg, borderPaint,
                                cardTitlePaint, cardMetaPaint, captionPaint
                            )
                            if (item.photo != null) {
                                item.photo.bitmap.recycle()
                                embeddedCount++
                            }
                        } else if (plan.stackVertically) {
                            val slotH = (availH - gap) / 2f
                            plan.items.forEachIndexed { idx, item ->
                                val top = contentTop + idx * (slotH + gap)
                                drawRecordCardWithPhoto(
                                    c, item.record, item.photo,
                                    RectF(margin, top, margin + availW, top + slotH),
                                    stripBg, accentBarPaint, photoBg, borderPaint,
                                    cardTitlePaint, cardMetaPaint, captionPaint
                                )
                                if (item.photo != null) {
                                    item.photo.bitmap.recycle()
                                    embeddedCount++
                                }
                            }
                        } else {
                            val slotW = (availW - gap) / 2f
                            plan.items.forEachIndexed { idx, item ->
                                val left = margin + idx * (slotW + gap)
                                drawRecordCardWithPhoto(
                                    c, item.record, item.photo,
                                    RectF(left, contentTop, left + slotW, contentTop + availH),
                                    stripBg, accentBarPaint, photoBg, borderPaint,
                                    cardTitlePaint, cardMetaPaint, captionPaint
                                )
                                if (item.photo != null) {
                                    item.photo.bitmap.recycle()
                                    embeddedCount++
                                }
                            }
                        }
                    }

                    is PdfPagePlan.MultiPhotoGrid -> {
                        val metaBarH = 40f
                        val metaRect = RectF(margin, contentTop, margin + availW, contentTop + metaBarH)
                        drawRecordMetaHeader(c, plan.record, metaRect, stripBg, accentBarPaint, borderPaint, cardTitlePaint, cardMetaPaint)

                        val gridTop = metaRect.bottom + 8f
                        val gridH = (contentBottom - gridTop).coerceAtLeast(40f)
                        val count = plan.photos.size

                        val cols: Int
                        val rows: Int
                        when {
                            count == 1 -> { cols = 1; rows = 1 }
                            count == 2 && plan.isLandscapePage -> { cols = 2; rows = 1 }
                            count == 2 -> { cols = 1; rows = 2 }
                            else -> { cols = 2; rows = 2 }
                        }
                        val cellW = (availW - gap * (cols - 1)) / cols
                        val cellH = (gridH - gap * (rows - 1)) / rows

                        plan.photos.forEachIndexed { idx, photo ->
                            val r = idx / cols
                            val col = idx % cols
                            val left = margin + col * (cellW + gap)
                            val top = gridTop + r * (cellH + gap)
                            val capH = 13f
                            val imgBox = Rect(
                                left.toInt(),
                                top.toInt(),
                                (left + cellW).toInt(),
                                (top + cellH - capH).toInt()
                            )
                            PhotoProcessor.drawBitmapAspectFit(c, photo.bitmap, imgBox, photoBg, borderPaint)
                            c.drawText(
                                "Photo ${photo.indexInRecord} of ${photo.totalInRecord} · ${if (photo.isLandscape) "Landscape" else "Portrait"}",
                                left + 3f,
                                top + cellH - 3f,
                                captionPaint
                            )
                            photo.bitmap.recycle()
                            embeddedCount++
                        }
                    }

                    is PdfPagePlan.TextOnlyBundle -> {
                        var y = contentTop
                        val cardH = 74f
                        plan.records.forEach { rec ->
                            val rect = RectF(margin, y, margin + availW, y + cardH)
                            drawRecordMetaHeader(c, rec, rect, stripBg, accentBarPaint, borderPaint, cardTitlePaint, cardMetaPaint, extraLine = "No photo attachments uploaded for this record.")
                            y += cardH + gap
                        }
                    }
                }

                doc.finishPage(page)
            }
        }

        doc.writeTo(outputStream)
        doc.close()
        return ExportPhotoStats(
            recordsExported = sorted.size,
            photosEmbedded = embeddedCount,
            photosRequested = requestedCount
        )
    }

    private fun drawRecordMetaHeader(
        canvas: Canvas,
        rec: MergeablePermitRecord,
        rect: RectF,
        bgPaint: Paint,
        accentPaint: Paint,
        borderPaint: Paint,
        titlePaint: Paint,
        metaPaint: Paint,
        extraLine: String? = null
    ) {
        canvas.drawRect(rect, bgPaint)
        canvas.drawRect(RectF(rect.left, rect.top, rect.left + 3.5f, rect.bottom), accentPaint)
        canvas.drawRect(rect, borderPaint)
        val x = rect.left + 9f
        val maxChars = ((rect.width() - 18f) / 4.4f).toInt().coerceAtLeast(24)
        canvas.drawText(
            "${rec.module.tabLabel} · ${rec.formattedSerial}   |   ${rec.date}".take(maxChars),
            x, rect.top + 14f, titlePaint
        )
        canvas.drawText(
            "Location: ${rec.location} · By: ${rec.submittedByName}".take(maxChars + 10),
            x, rect.top + 26f, metaPaint
        )
        canvas.drawText(
            "Details: ${rec.summary}".take(maxChars + 14),
            x, rect.top + 36.5f, metaPaint
        )
        if (!extraLine.isNullOrBlank() && rect.height() >= 58f) {
            canvas.drawText(extraLine, x, rect.top + 54f, metaPaint)
        }
    }

    private fun drawRecordCardWithPhoto(
        canvas: Canvas,
        rec: MergeablePermitRecord,
        photo: DecodedRecordPhoto?,
        rect: RectF,
        stripBg: Paint,
        accentPaint: Paint,
        photoBg: Paint,
        borderPaint: Paint,
        titlePaint: Paint,
        metaPaint: Paint,
        captionPaint: Paint
    ) {
        val headerH = 42f
        val headerRect = RectF(rect.left, rect.top, rect.right, rect.top + headerH)
        drawRecordMetaHeader(canvas, rec, headerRect, stripBg, accentPaint, borderPaint, titlePaint, metaPaint)
        if (photo != null) {
            val imgTop = headerRect.bottom + 3f
            val capH = 12f
            val imgBox = Rect(
                rect.left.toInt(),
                imgTop.toInt(),
                rect.right.toInt(),
                (rect.bottom - capH).toInt().coerceAtLeast(imgTop.toInt() + 20)
            )
            PhotoProcessor.drawBitmapAspectFit(canvas, photo.bitmap, imgBox, photoBg, borderPaint)
            canvas.drawText(
                "Photo 1 of 1 · ${if (photo.isLandscape) "Landscape" else "Portrait"} (auto-fitted)",
                rect.left + 3f,
                rect.bottom - 2f,
                captionPaint
            )
        }
    }
}
