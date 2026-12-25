package com.example.data.dailyops

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.excel.StyledXlsxWriter
import com.example.data.model.SiteProfile
import java.io.OutputStream

object DailyOperationsExporter {

    fun writeManpowerXlsx(
        chronologicalRows: List<DailyManpowerRow>,
        siteProfile: SiteProfile?,
        outputStream: OutputStream
    ) {
        val headers = listOf(
            "Date", "Day Staff (A)", "Day Workers (B)", "Day Hrs (E)", "Day Man-Hrs (F)",
            "Night Staff (C)", "Night Workers (D)", "Night Hrs (G)", "Night Man-Hrs (H)",
            "Man-Days/Day", "Working Hrs/Day", "Total Man-Hrs/Day",
            "Cumulative Man-Days", "Cumulative Safe Man-Hrs", "Cumulative Days", "Remarks"
        )
        val rows = chronologicalRows.map { r ->
            val l = r.log
            listOf(
                l.displayDate,
                l.dayStaff.toString(),
                l.dayWorkers.toString(),
                DailyManpowerCalculator.formatPlainNumber(l.dayWorkingHours),
                DailyManpowerCalculator.formatPlainNumber(l.dayManHours),
                l.nightStaff.toString(),
                l.nightWorkers.toString(),
                DailyManpowerCalculator.formatPlainNumber(l.nightWorkingHours),
                DailyManpowerCalculator.formatPlainNumber(l.nightManHours),
                l.manDaysPerDay.toString(),
                DailyManpowerCalculator.formatPlainNumber(l.workingHoursPerDay),
                DailyManpowerCalculator.formatPlainNumber(l.totalManHoursPerDay),
                r.cumulativeManDays.toString(),
                DailyManpowerCalculator.formatPlainNumber(r.cumulativeManHours),
                r.cumulativeWorkingDays.toString(),
                l.remarks
            )
        }
        val colWidths = listOf(
            14.0, 12.0, 13.0, 12.0, 14.0,
            12.0, 13.0, 12.0, 14.0,
            14.0, 14.0, 16.0,
            16.0, 20.0, 14.0, 24.0
        )
        val siteName = siteProfile?.siteName?.ifBlank { siteProfile.companyName }
            ?: siteProfile?.companyName
            ?: "SENTRIX"
        StyledXlsxWriter.writeStandardRegister(
            sheetTitle = "Daily Manpower",
            siteBannerText = "Name of the Site: $siteName — Daily Manpower & Safe Man-Hours Register",
            subtitleText = siteProfile?.headerSubtitle.orEmpty(),
            headers = headers,
            colWidths = colWidths,
            rows = rows,
            centeredCols = (0..14).toSet(),
            boldHighlightCols = setOf(11, 12, 13),
            numericCols = (1..14).toSet(),
            outputStream = outputStream
        )
    }

    fun writeManpowerPdf(
        chronologicalRows: List<DailyManpowerRow>,
        siteProfile: SiteProfile?,
        outputStream: OutputStream
    ) {
        val doc = PdfDocument()
        val pageW = 842 // A4 Landscape
        val pageH = 595
        val margin = 24f
        val hdrBg = Paint().apply { color = com.example.data.pdf.SentrixPdfBranding.NAVY_PRIMARY }
        val tblHdrBg = Paint().apply { color = com.example.data.pdf.SentrixPdfBranding.ICE_TABLE_HEADER }
        val border = Paint().apply { color = com.example.data.pdf.SentrixPdfBranding.COOL_BORDER; style = Paint.Style.STROKE; strokeWidth = 0.6f }
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 13f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = com.example.data.pdf.SentrixPdfBranding.ICE_SUBTITLE; textSize = 9f }
        val thP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = com.example.data.pdf.SentrixPdfBranding.NAVY_PRIMARY; textSize = 7.4f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val tdP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = com.example.data.pdf.SentrixPdfBranding.BODY_INK; textSize = 7.4f }

        val cols = listOf(
            "Date" to 64f, "D.Stf" to 38f, "D.Wrk" to 42f, "D.Hr" to 34f, "D.MH" to 52f,
            "N.Stf" to 38f, "N.Wrk" to 42f, "N.Hr" to 34f, "N.MH" to 52f,
            "M-Days" to 48f, "W.Hr" to 36f, "Tot.MH" to 58f,
            "Cum.MD" to 60f, "Cum.MH" to 74f, "Days" to 42f, "By" to 80f
        )

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
        var c = page.canvas

        fun drawHeader(): Float {
            com.example.data.pdf.SentrixPdfBranding.drawHeader(
                canvas = c,
                pageWidth = pageW.toFloat(),
                headerHeight = 48f,
                title = "${siteProfile?.companyName ?: "SENTRIX"} — Daily Manpower & Safe Man-Hours Register",
                subtitle = "${siteProfile?.headerSubtitle.orEmpty()}  |  Page $pageNum",
                margin = margin,
                titlePaint = titleP,
                subtitlePaint = subP
            )
            com.example.data.pdf.SentrixPdfBranding.drawFooter(c, pageW.toFloat(), pageH.toFloat(), margin, pageNum)
            val y = 58f
            c.drawRect(margin, y, pageW - margin, y + 20f, tblHdrBg)
            var x = margin
            cols.forEach { (label, w) ->
                c.drawRect(x, y, x + w, y + 20f, border)
                c.drawText(label, x + 3f, y + 13f, thP)
                x += w
            }
            return y + 20f
        }

        var y = drawHeader()
        chronologicalRows.forEach { row ->
            if (y + 18f > pageH - 24f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                c = page.canvas
                y = drawHeader()
            }
            val l = row.log
            val values = listOf(
                l.displayDate, l.dayStaff.toString(), l.dayWorkers.toString(),
                DailyManpowerCalculator.formatPlainNumber(l.dayWorkingHours),
                DailyManpowerCalculator.formatPlainNumber(l.dayManHours),
                l.nightStaff.toString(), l.nightWorkers.toString(),
                DailyManpowerCalculator.formatPlainNumber(l.nightWorkingHours),
                DailyManpowerCalculator.formatPlainNumber(l.nightManHours),
                l.manDaysPerDay.toString(),
                DailyManpowerCalculator.formatPlainNumber(l.workingHoursPerDay),
                DailyManpowerCalculator.formatPlainNumber(l.totalManHoursPerDay),
                row.cumulativeManDays.toString(),
                DailyManpowerCalculator.formatNumber(row.cumulativeManHours),
                row.cumulativeWorkingDays.toString(),
                l.submittedByName.take(12)
            )
            var x = margin
            values.forEachIndexed { idx, v ->
                val w = cols[idx].second
                c.drawRect(x, y, x + w, y + 18f, border)
                c.drawText(v, x + 3f, y + 12f, tdP)
                x += w
            }
            y += 18f
        }
        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun writeDailyPermitsXlsx(
        logs: List<DailyPermitLog>,
        siteProfile: SiteProfile?,
        outputStream: OutputStream
    ) {
        val sortedLogs = logs.sortedBy { it.dateIso }
        val latestCfg = sortedLogs.lastOrNull { it.customCategoriesJson.isNotBlank() }?.parsedCustomConfig
            ?: DailyPermitCustomConfig()
        val headers = listOf(
            "Sl.No", "Date",
            "Day ${latestCfg.hotWorkLabel}", "Day ${latestCfg.generalColdLabel}", "Day ${latestCfg.liftingLabel}",
            "Day ${latestCfg.heightLabel}", "Day ${latestCfg.otherLabel}", "Total Day",
            "Night ${latestCfg.hotWorkLabel}", "Night ${latestCfg.generalColdLabel}", "Night ${latestCfg.liftingLabel}",
            "Night ${latestCfg.heightLabel}", "Night ${latestCfg.otherLabel}", "Total Night",
            "Grand Total", "Remarks & Custom Categories"
        )
        val rows = sortedLogs.map { l ->
            val extrasSummary = l.parsedCustomConfig.extraCategories
                .filter { it.dayCount > 0 || it.nightCount > 0 }
                .joinToString("; ") { "${it.name}: D${it.dayCount}/N${it.nightCount}" }
            val combinedRemarks = listOf(l.remarks.trim(), extrasSummary)
                .filter { it.isNotBlank() }
                .joinToString(" | ")
            listOf(
                l.formattedSerial, l.displayDate,
                l.dayHotWork.toString(), l.dayGeneralCold.toString(), l.dayLifting.toString(),
                l.dayHeight.toString(), l.dayOtherPermits.toString(), l.totalDayPermits.toString(),
                l.nightHotWork.toString(), l.nightGeneralCold.toString(), l.nightLifting.toString(),
                l.nightHeight.toString(), l.nightOtherPermits.toString(), l.totalNightPermits.toString(),
                l.grandTotal.toString(), combinedRemarks
            )
        }
        val colWidths = listOf(
            10.0, 14.0,
            12.0, 13.0, 11.0, 11.0, 11.0, 12.0,
            12.0, 13.0, 11.0, 11.0, 11.0, 12.0,
            14.0, 28.0
        )
        val siteName = siteProfile?.siteName?.ifBlank { siteProfile.companyName }
            ?: siteProfile?.companyName
            ?: "SENTRIX"
        StyledXlsxWriter.writeStandardRegister(
            sheetTitle = "Daily Permits",
            siteBannerText = "Name of the Site: $siteName — Daily Work Permit Summary",
            subtitleText = siteProfile?.headerSubtitle.orEmpty(),
            headers = headers,
            colWidths = colWidths,
            rows = rows,
            centeredCols = (0..14).toSet(),
            boldHighlightCols = setOf(7, 13, 14),
            numericCols = (2..14).toSet(),
            outputStream = outputStream
        )
    }

    fun writeDailyPermitsPdf(
        logs: List<DailyPermitLog>,
        siteProfile: SiteProfile?,
        outputStream: OutputStream
    ) {
        val doc = PdfDocument()
        val pageW = 842
        val pageH = 595
        val margin = 24f
        val hdrBg = Paint().apply { color = com.example.data.pdf.SentrixPdfBranding.NAVY_PRIMARY }
        val tblHdrBg = Paint().apply { color = com.example.data.pdf.SentrixPdfBranding.ICE_TABLE_HEADER }
        val border = Paint().apply { color = com.example.data.pdf.SentrixPdfBranding.COOL_BORDER; style = Paint.Style.STROKE; strokeWidth = 0.6f }
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 13f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = com.example.data.pdf.SentrixPdfBranding.ICE_SUBTITLE; textSize = 9f }
        val thP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = com.example.data.pdf.SentrixPdfBranding.NAVY_PRIMARY; textSize = 7.4f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val tdP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = com.example.data.pdf.SentrixPdfBranding.BODY_INK; textSize = 7.4f }

        val sortedLogs = logs.sortedBy { it.dateIso }
        val latestCfg = sortedLogs.lastOrNull { it.customCategoriesJson.isNotBlank() }?.parsedCustomConfig
            ?: DailyPermitCustomConfig()

        val cols = listOf(
            "Date" to 72f,
            "D.${latestCfg.hotWorkLabel.take(4)}" to 42f,
            "D.${latestCfg.generalColdLabel.take(4)}" to 42f,
            "D.${latestCfg.liftingLabel.take(4)}" to 42f,
            "D.${latestCfg.heightLabel.take(4)}" to 42f,
            "D.${latestCfg.otherLabel.take(4)}" to 42f,
            "Tot.D" to 48f,
            "N.${latestCfg.hotWorkLabel.take(4)}" to 42f,
            "N.${latestCfg.generalColdLabel.take(4)}" to 42f,
            "N.${latestCfg.liftingLabel.take(4)}" to 42f,
            "N.${latestCfg.heightLabel.take(4)}" to 42f,
            "N.${latestCfg.otherLabel.take(4)}" to 42f,
            "Tot.N" to 48f,
            "Grand" to 52f,
            "Remarks / Custom" to 154f
        )

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
        var c = page.canvas

        fun drawHeader(): Float {
            com.example.data.pdf.SentrixPdfBranding.drawHeader(
                canvas = c,
                pageWidth = pageW.toFloat(),
                headerHeight = 48f,
                title = "${siteProfile?.companyName ?: "SENTRIX"} — Daily Work Permit Summary",
                subtitle = "${siteProfile?.headerSubtitle.orEmpty()}  |  Page $pageNum",
                margin = margin,
                titlePaint = titleP,
                subtitlePaint = subP
            )
            com.example.data.pdf.SentrixPdfBranding.drawFooter(c, pageW.toFloat(), pageH.toFloat(), margin, pageNum)
            val y = 58f
            c.drawRect(margin, y, pageW - margin, y + 20f, tblHdrBg)
            var x = margin
            cols.forEach { (label, w) ->
                c.drawRect(x, y, x + w, y + 20f, border)
                c.drawText(label, x + 3f, y + 13f, thP)
                x += w
            }
            return y + 20f
        }

        var y = drawHeader()
        sortedLogs.forEach { l ->
            if (y + 18f > pageH - 24f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                c = page.canvas
                y = drawHeader()
            }
            val extrasSummary = l.parsedCustomConfig.extraCategories
                .filter { it.dayCount > 0 || it.nightCount > 0 }
                .joinToString(",") { "${it.name.take(8)}:${it.dayCount}/${it.nightCount}" }
            val remarkCell = listOf(l.remarks.trim(), extrasSummary)
                .filter { it.isNotBlank() }
                .joinToString(" | ")
                .take(30)
            val values = listOf(
                l.displayDate, l.dayHotWork.toString(), l.dayGeneralCold.toString(), l.dayLifting.toString(),
                l.dayHeight.toString(), l.dayOtherPermits.toString(), l.totalDayPermits.toString(),
                l.nightHotWork.toString(), l.nightGeneralCold.toString(), l.nightLifting.toString(),
                l.nightHeight.toString(), l.nightOtherPermits.toString(), l.totalNightPermits.toString(),
                l.grandTotal.toString(), remarkCell
            )
            var x = margin
            values.forEachIndexed { idx, v ->
                val w = cols[idx].second
                c.drawRect(x, y, x + w, y + 18f, border)
                c.drawText(v, x + 3f, y + 12f, tdP)
                x += w
            }
            y += 18f
        }
        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }
}
