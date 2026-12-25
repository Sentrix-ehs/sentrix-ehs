package com.example.data.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.library.LibraryLanguageMode
import com.example.data.library.PosterPaperSize
import com.example.data.library.SafetyLibraryCategory
import com.example.data.library.SafetyLibraryItem
import com.example.data.media.PhotoProcessor
import com.example.data.model.SiteProfile
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream

object SafetyPosterPdfGenerator {

    fun writePosterPdf(
        item: SafetyLibraryItem,
        languageMode: LibraryLanguageMode,
        paperSize: PosterPaperSize,
        siteProfile: SiteProfile?,
        outputStream: OutputStream
    ) {
        val doc = PdfDocument()
        val pageW = paperSize.widthPoints
        val pageH = paperSize.heightPoints
        val scale = pageW / 595f
        val margin = 28f * scale
        val contentW = pageW - 2f * margin

        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        val c = page.canvas

        val accentColor = categoryAccentInt(item.category)
        val headerPaint = Paint().apply { color = accentColor }
        val softBgPaint = Paint().apply { color = SentrixPdfBranding.SOFT_BG }
        val greenBgPaint = Paint().apply { color = Color.rgb(236, 248, 223) }
        val redBgPaint = Paint().apply { color = Color.rgb(254, 238, 238) }
        val amberBgPaint = Paint().apply { color = Color.rgb(255, 245, 232) }
        val borderPaint = Paint().apply { color = SentrixPdfBranding.COOL_BORDER; style = Paint.Style.STROKE; strokeWidth = 1f * scale }

        // Top Header Band with SENTRIX electric-blue & safety-lime bottom accent stripe
        val hdrH = 84f * scale
        c.drawRect(0f, 0f, pageW.toFloat(), hdrH, headerPaint)
        c.drawRect(0f, hdrH - 4f * scale, pageW.toFloat(), hdrH, Paint().apply { color = SentrixPdfBranding.ELECTRIC_BLUE })
        c.drawRect(0f, hdrH - 4f * scale, margin + 88f * scale, hdrH, Paint().apply { color = SentrixPdfBranding.SAFETY_LIME })

        var titleStartX = margin
        val logoBmp = PhotoProcessor.decodeBase64ToBitmap(siteProfile?.logoBase64)
            ?: SentrixPdfBranding.getShieldBitmap()
        if (logoBmp != null) {
            val box = 48f * scale
            val dest = RectF(margin, 16f * scale, margin + box, 16f * scale + box)
            c.drawRoundRect(dest, 8f * scale, 8f * scale, Paint().apply { color = Color.WHITE })
            val pad = 3f * scale
            c.drawBitmap(logoBmp, null, RectF(dest.left + pad, dest.top + pad, dest.right - pad, dest.bottom - pad), Paint(Paint.FILTER_BITMAP_FLAG))
            titleStartX += box + 12f * scale
        }

        val siteLabel = siteProfile?.companyName?.ifBlank { "SENTRIX" } ?: "SENTRIX"
        val siteSub = siteProfile?.headerSubtitle?.ifBlank { "Intelligent EHS Management" } ?: "Intelligent EHS Management"
        val topLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SentrixPdfBranding.ICE_SUBTITLE
            textSize = 10f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        c.drawText("$siteLabel  ·  ${item.category.titleEn.uppercase()}", titleStartX, 28f * scale, topLabelPaint)
        drawWrappedText(c, item.titleFor(languageMode), titlePaint, titleStartX, 34f * scale, (pageW - margin - titleStartX).toInt())

        var y = hdrH + 16f * scale

        // Key Safety Message Callout
        val msg = item.safetyMessageFor(languageMode).ifBlank { item.descriptionFor(languageMode) }
        val msgPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(120, 40, 10)
            textSize = 11.5f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val msgHeight = measureWrappedHeight(msg, msgPaint, (contentW - 24f * scale).toInt()) + 20f * scale
        c.drawRoundRect(RectF(margin, y, pageW - margin, y + msgHeight), 10f * scale, 10f * scale, amberBgPaint)
        c.drawRoundRect(RectF(margin, y, pageW - margin, y + msgHeight), 10f * scale, 10f * scale, borderPaint)
        drawWrappedText(c, msg, msgPaint, margin + 12f * scale, y + 10f * scale, (contentW - 24f * scale).toInt())
        y += msgHeight + 14f * scale

        val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 11.5f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 38, 34)
            textSize = 9.8f * scale
        }

        // Hazards + Controls / Checklist
        val hazards = item.hazardsFor(languageMode)
        if (hazards.isNotEmpty() && y < pageH - 180f * scale) {
            c.drawText(if (languageMode == LibraryLanguageMode.HINDI) "मुख्य खतरे (Key Hazards)" else "KEY HAZARDS", margin, y + 12f * scale, sectionTitlePaint)
            y += 18f * scale
            val text = hazards.joinToString("\n") { "• $it" }
            val h = measureWrappedHeight(text, bodyPaint, (contentW - 20f * scale).toInt()) + 14f * scale
            c.drawRoundRect(RectF(margin, y, pageW - margin, y + h), 8f * scale, 8f * scale, softBgPaint)
            drawWrappedText(c, text, bodyPaint, margin + 10f * scale, y + 7f * scale, (contentW - 20f * scale).toInt())
            y += h + 12f * scale
        }

        val controls = item.controlsFor(languageMode).ifEmpty { item.checklistFor(languageMode) }
        if (controls.isNotEmpty() && y < pageH - 160f * scale) {
            c.drawText(if (languageMode == LibraryLanguageMode.HINDI) "सुरक्षा नियंत्रण उपाय (Preventive Controls)" else "MANDATORY PREVENTIVE CONTROLS", margin, y + 12f * scale, sectionTitlePaint)
            y += 18f * scale
            val text = controls.joinToString("\n") { "✓ $it" }
            val h = measureWrappedHeight(text, bodyPaint, (contentW - 20f * scale).toInt()) + 16f * scale
            c.drawRoundRect(RectF(margin, y, pageW - margin, y + h), 8f * scale, 8f * scale, greenBgPaint)
            drawWrappedText(c, text, bodyPaint, margin + 10f * scale, y + 8f * scale, (contentW - 20f * scale).toInt())
            y += h + 12f * scale
        }

        // Do's & Don'ts side-by-side
        val dos = item.dosFor(languageMode)
        val donts = item.dontsFor(languageMode)
        if ((dos.isNotEmpty() || donts.isNotEmpty()) && y < pageH - 140f * scale) {
            val colW = (contentW - 12f * scale) / 2f
            val dosText = dos.joinToString("\n") { "✓ $it" }
            val dontsText = donts.joinToString("\n") { "✗ $it" }
            val boxH = maxOf(
                measureWrappedHeight(dosText, bodyPaint, (colW - 16f * scale).toInt()),
                measureWrappedHeight(dontsText, bodyPaint, (colW - 16f * scale).toInt())
            ) + 32f * scale
            val cappedH = boxH.coerceAtMost(pageH - y - 92f * scale).coerceAtLeast(50f * scale)

            c.drawRoundRect(RectF(margin, y, margin + colW, y + cappedH), 8f * scale, 8f * scale, greenBgPaint)
            c.drawText(if (languageMode == LibraryLanguageMode.HINDI) "क्या करें (DO's)" else "DO's", margin + 8f * scale, y + 16f * scale, TextPaint(sectionTitlePaint).apply { color = Color.rgb(47, 117, 0) })
            drawWrappedText(c, dosText, bodyPaint, margin + 8f * scale, y + 22f * scale, (colW - 16f * scale).toInt())

            val rightX = margin + colW + 12f * scale
            c.drawRoundRect(RectF(rightX, y, rightX + colW, y + cappedH), 8f * scale, 8f * scale, redBgPaint)
            c.drawText(if (languageMode == LibraryLanguageMode.HINDI) "क्या न करें (DON'Ts)" else "DON'Ts", rightX + 8f * scale, y + 16f * scale, TextPaint(sectionTitlePaint).apply { color = Color.rgb(185, 28, 28) })
            drawWrappedText(c, dontsText, bodyPaint, rightX + 8f * scale, y + 22f * scale, (colW - 16f * scale).toInt())
            y += cappedH + 12f * scale
        }

        // PPE Strip
        val ppe = item.ppeFor(languageMode)
        if (ppe.isNotEmpty() && y < pageH - 64f * scale) {
            val ppeLine = (if (languageMode == LibraryLanguageMode.HINDI) "अनिवार्य पीपीई: " else "REQUIRED PPE: ") + ppe.joinToString("  •  ")
            c.drawRoundRect(RectF(margin, y, pageW - margin, y + 28f * scale), 6f * scale, 6f * scale, softBgPaint)
            drawWrappedText(c, ppeLine, TextPaint(bodyPaint).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }, margin + 10f * scale, y + 8f * scale, (contentW - 20f * scale).toInt())
        }

        // Footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SentrixPdfBranding.MUTED_INK
            textSize = 8.5f * scale
        }
        c.drawLine(margin, pageH - 34f * scale, pageW - margin, pageH - 34f * scale, borderPaint)
        c.drawText("SENTRIX · $siteLabel  |  $siteSub  |  ${item.sourceCitation()}", margin, pageH - 18f * scale, footerPaint)

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                runCatching {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                }.fold(
                    onSuccess = { callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES)) },
                    onFailure = { callback.onWriteFailed(it.message) }
                )
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    private fun categoryAccentInt(cat: SafetyLibraryCategory): Int = when (cat) {
        SafetyLibraryCategory.FIRE_EMERGENCY -> Color.rgb(185, 28, 28)
        SafetyLibraryCategory.STOP_WORK_AUTHORITY -> Color.rgb(153, 27, 27)
        SafetyLibraryCategory.ELECTRICAL_LOTO -> Color.rgb(180, 83, 9)
        SafetyLibraryCategory.CHEMICAL_SAFETY -> Color.rgb(109, 40, 217)
        SafetyLibraryCategory.CLEANROOM_SEMICONDUCTOR -> Color.rgb(14, 116, 144)
        SafetyLibraryCategory.LIFTING_RIGGING -> Color.rgb(3, 105, 161)
        else -> SentrixPdfBranding.NAVY_PRIMARY
    }

    private fun drawWrappedText(canvas: Canvas, text: String, paint: TextPaint, x: Float, y: Float, width: Int) {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(40))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.05f)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun measureWrappedHeight(text: String, paint: TextPaint, width: Int): Float {
        if (text.isBlank()) return 0f
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(40))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.05f)
            .build()
            .height
            .toFloat()
    }
}
