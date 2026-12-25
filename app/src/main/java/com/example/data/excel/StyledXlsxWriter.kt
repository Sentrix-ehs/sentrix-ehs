package com.example.data.excel

import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * Permanent, standards-compliant ECMA-376 OOXML (.xlsx) workbook writer.
 *
 * Guarantees crisp thin black borders on every cell (including all covered cells inside merged ranges),
 * explicit column widths, text wrapping, vertical centering, frozen headers, landscape A4 fit-to-width
 * print layout, live Excel formulas with pre-computed cached values, status color fills, and
 * standard twoCellAnchor JPEG photo embedding inside cells.
 */
enum class XlsxStyle(val id: Int) {
    DEFAULT_PLAIN(0),
    BANNER_BLUE(1),            // Row 1 Site Banner (#D9E1F2, 12pt bold centered, thin black border)
    KPI_PINK(2),               // Row 2 "Total Observations" (#F8E4E4, 10pt bold centered, thin black border)
    KPI_COUNT(3),              // Row 2 Numeric Count / Formula cell (#FFFFFF, 10pt bold centered, thin black border)
    STATUS_OPEN_RED(4),        // "Open" KPI & Status fill (#FF0000, 10pt bold black centered, thin black border)
    STATUS_WIP_YELLOW(5),      // "Work in progress" KPI & Status fill (#FFFF00, 10pt bold black centered, thin black border)
    STATUS_CLOSED_GREEN(6),    // "Closed" KPI & Status fill (#00B050, 10pt bold black centered, thin black border)
    TABLE_HEADER_WHITE(7),     // Row 3 Observations column headers (#FFFFFF, 10pt bold centered, thin black border)
    DATA_CENTER(8),            // Standard centered bordered data cell (#FFFFFF, 10pt, wrap)
    DATA_LEFT(9),              // Standard left-aligned bordered data cell (#FFFFFF, 10pt, wrap)
    PHOTO_CELL(10),            // Photo cell with bottom-centered caption ("+N more", 9pt italic, thin black border)
    TABLE_HEADER_EMERALD(11),  // Corporate Deep Emerald header (#044E39, 10pt bold white centered, thin black border)
    SUBTITLE_SOFT_EMERALD(12), // Soft Emerald metadata bar (#E6F4EE, 10pt bold dark emerald centered, thin black border)
    DATA_ZEBRA_CENTER(13),     // Subtle alternating row centered bordered cell (#F8FAFC)
    DATA_ZEBRA_LEFT(14),       // Subtle alternating row left-aligned bordered cell (#F8FAFC)
    DATA_BOLD_CENTER(15)       // Highlighted total/cumulative cell (#E6F4EE, 10pt bold centered, thin black border)
}

sealed class XlsxCellValue {
    data class Text(val value: String) : XlsxCellValue()
    data class Integer(val value: Long) : XlsxCellValue()
    data class Decimal(val value: Double) : XlsxCellValue()
    data class Formula(val formula: String, val cachedValue: Double) : XlsxCellValue()
    data object Blank : XlsxCellValue()
}

data class XlsxCell(
    val colIndex: Int, // 0-based (0 = A, 14 = O)
    val value: XlsxCellValue,
    val style: XlsxStyle
)

data class XlsxRow(
    val rowNumber: Int, // 1-based Excel row index
    val heightPt: Double,
    val cells: List<XlsxCell>
)

data class XlsxMerge(
    val startRow: Int, // 1-based
    val startCol: Int, // 0-based
    val endRow: Int,   // 1-based
    val endCol: Int,   // 0-based
    val borderStyle: XlsxStyle
)

data class XlsxEmbeddedImage(
    val rowNumber: Int,           // 1-based Excel row index
    val colIndex: Int,            // 0-based column index
    val colWidthChars: Double,
    val rowHeightPt: Double,
    val jpegBytes: ByteArray,
    val reserveBottomLabelPt: Double = 0.0,
    val imageWidthPx: Int = 0,
    val imageHeightPx: Int = 0
)

data class ExportPhotoStats(
    val recordsExported: Int,
    val photosEmbedded: Int,
    val photosRequested: Int = photosEmbedded
) {
    fun formatSummary(reportLabel: String, actionVerb: String): String = when {
        photosEmbedded > 0 ->
            "$reportLabel $actionVerb ($recordsExported records · $photosEmbedded photo${if (photosEmbedded == 1) "" else "s"} embedded)."
        photosRequested > 0 ->
            "$reportLabel $actionVerb ($recordsExported records · photos could not be loaded; check network)."
        else ->
            "$reportLabel $actionVerb ($recordsExported records)."
    }
}

object StyledXlsxWriter {

    fun colName(zeroBasedIndex: Int): String {
        var n = zeroBasedIndex + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.insert(0, ('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.toString()
    }

    fun cellRef(rowNumber: Int, colIndex: Int): String = "${colName(colIndex)}$rowNumber"

    /**
     * Pure-Kotlin Base64 decoder (works identically on Android API 24+ and JVM unit tests).
     * Strips any optional `data:image/...;base64,` URI prefix.
     */
    fun decodeBase64Bytes(rawBase64: String?): ByteArray? {
        if (rawBase64.isNullOrBlank()) return null
        val cleaned = rawBase64
            .substringAfter("base64,", rawBase64)
            .filter { !it.isWhitespace() }
        if (cleaned.length < 4) return null

        val table = IntArray(128) { -1 }
        for (i in 0..25) table['A'.code + i] = i
        for (i in 0..25) table['a'.code + i] = i + 26
        for (i in 0..9) table['0'.code + i] = i + 52
        table['+'.code] = 62
        table['/'.code] = 63
        table['-'.code] = 62 // URL-safe support
        table['_'.code] = 63

        val out = ByteArray((cleaned.length * 3) / 4 + 3)
        var outIdx = 0
        var buffer = 0
        var bitsCollected = 0
        for (ch in cleaned) {
            if (ch == '=') break
            val code = ch.code
            if (code >= 128) return null
            val value = table[code]
            if (value < 0) return null
            buffer = (buffer shl 6) or value
            bitsCollected += 6
            if (bitsCollected >= 8) {
                bitsCollected -= 8
                out[outIdx++] = ((buffer shr bitsCollected) and 0xFF).toByte()
            }
        }
        return if (outIdx > 0) out.copyOf(outIdx) else null
    }

    /**
     * Pure-Kotlin JPEG / PNG pixel dimension parser so Excel drawings preserve true aspect ratios
     * without requiring Android BitmapFactory (works identically on Android & JVM tests).
     */
    fun readImageDimensionsPx(bytes: ByteArray): Pair<Int, Int>? {
        if (bytes.size < 24) return null
        // PNG header: 89 50 4E 47 0D 0A 1A 0A, IHDR width@16..19, height@20..23
        if ((bytes[0].toInt() and 0xFF) == 0x89 &&
            (bytes[1].toInt() and 0xFF) == 0x50 &&
            (bytes[2].toInt() and 0xFF) == 0x4E &&
            (bytes[3].toInt() and 0xFF) == 0x47
        ) {
            val w = ((bytes[16].toInt() and 0xFF) shl 24) or
                ((bytes[17].toInt() and 0xFF) shl 16) or
                ((bytes[18].toInt() and 0xFF) shl 8) or
                (bytes[19].toInt() and 0xFF)
            val h = ((bytes[20].toInt() and 0xFF) shl 24) or
                ((bytes[21].toInt() and 0xFF) shl 16) or
                ((bytes[22].toInt() and 0xFF) shl 8) or
                (bytes[23].toInt() and 0xFF)
            return if (w in 1..20000 && h in 1..20000) w to h else null
        }
        // JPEG header: FF D8
        if ((bytes[0].toInt() and 0xFF) == 0xFF && (bytes[1].toInt() and 0xFF) == 0xD8) {
            var pos = 2
            while (pos + 9 < bytes.size) {
                while (pos < bytes.size && (bytes[pos].toInt() and 0xFF) != 0xFF) pos++
                while (pos < bytes.size && (bytes[pos].toInt() and 0xFF) == 0xFF) pos++
                if (pos >= bytes.size) break
                val marker = bytes[pos].toInt() and 0xFF
                pos++
                if (marker == 0xD9 || marker == 0xDA) break
                if (marker == 0x01 || (marker in 0xD0..0xD7)) continue
                if (pos + 1 >= bytes.size) break
                val segLen = ((bytes[pos].toInt() and 0xFF) shl 8) or (bytes[pos + 1].toInt() and 0xFF)
                if (segLen < 2) break
                // SOF0..SOF3, SOF5..SOF7, SOF9..SOF11, SOF13..SOF15
                val isSof = (marker in 0xC0..0xC3) || (marker in 0xC5..0xC7) ||
                    (marker in 0xC9..0xCB) || (marker in 0xCD..0xCF)
                if (isSof && pos + 6 < bytes.size) {
                    val h = ((bytes[pos + 3].toInt() and 0xFF) shl 8) or (bytes[pos + 4].toInt() and 0xFF)
                    val w = ((bytes[pos + 5].toInt() and 0xFF) shl 8) or (bytes[pos + 6].toInt() and 0xFF)
                    return if (w in 1..20000 && h in 1..20000) w to h else null
                }
                pos += segLen
            }
        }
        return null
    }

    fun isPngBytes(bytes: ByteArray): Boolean =
        bytes.size >= 8 &&
            (bytes[0].toInt() and 0xFF) == 0x89 &&
            (bytes[1].toInt() and 0xFF) == 0x50 &&
            (bytes[2].toInt() and 0xFF) == 0x4E &&
            (bytes[3].toInt() and 0xFF) == 0x47

    /**
     * Estimates a clean row height in points based on text wrapping across columns.
     */
    fun estimateRowHeightPt(
        texts: List<String>,
        colWidths: List<Double>,
        minHeightPt: Double = 24.0,
        maxHeightPt: Double = 140.0
    ): Double {
        var maxLines = 1
        texts.forEachIndexed { idx, txt ->
            if (txt.isNotBlank()) {
                val widthChars = (colWidths.getOrNull(idx) ?: 16.0).coerceAtLeast(8.0)
                val usableChars = max(6.0, widthChars - 2.0)
                val lines = txt.split('\n').sumOf { paragraph ->
                    max(1, ceil(paragraph.length / usableChars).toInt())
                }
                if (lines > maxLines) maxLines = lines
            }
        }
        return (maxLines * 14.5 + 10.0).coerceIn(minHeightPt, maxHeightPt)
    }

    /**
     * Writes a complete, fully bordered standard EHS corporate register workbook
     * (used by Good Practices, Daily Manpower, Daily Permits, Near Miss, CAPA, and First Aid).
     * Returns the count of embedded images written into the workbook.
     */
    fun writeStandardRegister(
        sheetTitle: String,
        siteBannerText: String,
        subtitleText: String,
        headers: List<String>,
        colWidths: List<Double>,
        rows: List<List<String>>,
        centeredCols: Set<Int> = emptySet(),
        boldHighlightCols: Set<Int> = emptySet(),
        statusColIndex: Int? = null,
        numericCols: Set<Int> = emptySet(),
        photoColIndex: Int? = null,
        photoBytesByRow: Map<Int, ByteArray> = emptyMap(),
        photoColumns: Map<Int, Map<Int, ByteArray>> = emptyMap(),
        outputStream: OutputStream
    ): Int {
        val colCount = headers.size.coerceAtLeast(1)
        val lastCol = colCount - 1
        val normalizedWidths = List(colCount) { idx ->
            colWidths.getOrElse(idx) {
                (headers[idx].length + 6).coerceIn(12, 28).toDouble()
            }
        }

        val xlsxRows = mutableListOf<XlsxRow>()
        val merges = mutableListOf<XlsxMerge>()
        val images = mutableListOf<XlsxEmbeddedImage>()

        // Row 1: Merged Site & Register Banner
        xlsxRows.add(
            XlsxRow(
                rowNumber = 1,
                heightPt = 26.0,
                cells = listOf(
                    XlsxCell(0, XlsxCellValue.Text(siteBannerText), XlsxStyle.BANNER_BLUE)
                )
            )
        )
        if (lastCol > 0) {
            merges.add(XlsxMerge(1, 0, 1, lastCol, XlsxStyle.BANNER_BLUE))
        }

        // Row 2: Merged Subtitle / Live Record Summary Bar
        val resolvedSub = buildString {
            if (subtitleText.isNotBlank()) {
                append(subtitleText)
                append("   |   ")
            }
            append("Total Records: ${rows.size}")
        }
        xlsxRows.add(
            XlsxRow(
                rowNumber = 2,
                heightPt = 21.0,
                cells = listOf(
                    XlsxCell(0, XlsxCellValue.Text(resolvedSub), XlsxStyle.SUBTITLE_SOFT_EMERALD)
                )
            )
        )
        if (lastCol > 0) {
            merges.add(XlsxMerge(2, 0, 2, lastCol, XlsxStyle.SUBTITLE_SOFT_EMERALD))
        }

        // Row 3: Deep Emerald Corporate Column Headers
        xlsxRows.add(
            XlsxRow(
                rowNumber = 3,
                heightPt = 32.0,
                cells = headers.mapIndexed { cIdx, header ->
                    XlsxCell(cIdx, XlsxCellValue.Text(header), XlsxStyle.TABLE_HEADER_EMERALD)
                }
            )
        )

        val allPhotoCols: Map<Int, Map<Int, ByteArray>> = buildMap {
            if (photoColIndex != null) put(photoColIndex, photoBytesByRow)
            photoColumns.forEach { (cIdx, map) -> put(cIdx, map) }
        }

        // Row 4+: Full-bordered Data Rows
        rows.forEachIndexed { rIdx, rowValues ->
            val excelRow = 4 + rIdx
            val isZebra = rIdx % 2 == 1
            val hasPhoto = allPhotoCols.values.any { it[rIdx]?.isNotEmpty() == true }
            val baseHeight = estimateRowHeightPt(rowValues, normalizedWidths, minHeightPt = 24.0)
            val rowHeight = if (hasPhoto) max(baseHeight, 112.0) else baseHeight

            val cells = (0 until colCount).map { cIdx ->
                val raw = rowValues.getOrElse(cIdx) { "" }
                val style = when {
                    statusColIndex == cIdx -> resolveStatusStyle(raw, isZebra)
                    allPhotoCols.containsKey(cIdx) -> XlsxStyle.PHOTO_CELL
                    cIdx in boldHighlightCols -> XlsxStyle.DATA_BOLD_CENTER
                    cIdx in centeredCols -> if (isZebra) XlsxStyle.DATA_ZEBRA_CENTER else XlsxStyle.DATA_CENTER
                    else -> if (isZebra) XlsxStyle.DATA_ZEBRA_LEFT else XlsxStyle.DATA_LEFT
                }
                val cellValue = if (cIdx in numericCols) {
                    val cleanedNum = raw.replace(",", "").trim()
                    val asLong = cleanedNum.toLongOrNull()
                    val asDouble = cleanedNum.toDoubleOrNull()
                    when {
                        asLong != null -> XlsxCellValue.Integer(asLong)
                        asDouble != null -> XlsxCellValue.Decimal(asDouble)
                        raw.isBlank() -> XlsxCellValue.Blank
                        else -> XlsxCellValue.Text(raw)
                    }
                } else {
                    if (raw.isBlank()) XlsxCellValue.Blank else XlsxCellValue.Text(raw)
                }
                XlsxCell(cIdx, cellValue, style)
            }

            xlsxRows.add(XlsxRow(excelRow, rowHeight, cells))

            allPhotoCols.forEach { (pCol, rowMap) ->
                val imgBytes = rowMap[rIdx]
                if (imgBytes != null && imgBytes.isNotEmpty() && pCol in 0 until colCount) {
                    val hasCaption = rowValues.getOrElse(pCol) { "" }.isNotBlank()
                    val dims = readImageDimensionsPx(imgBytes)
                    images.add(
                        XlsxEmbeddedImage(
                            rowNumber = excelRow,
                            colIndex = pCol,
                            colWidthChars = normalizedWidths[pCol],
                            rowHeightPt = rowHeight,
                            jpegBytes = imgBytes,
                            reserveBottomLabelPt = if (hasCaption) 16.0 else 0.0,
                            imageWidthPx = dims?.first ?: 0,
                            imageHeightPx = dims?.second ?: 0
                        )
                    )
                }
            }
        }

        writeWorkbook(
            sheetTitle = sheetTitle,
            colWidths = normalizedWidths,
            rows = xlsxRows,
            merges = merges,
            images = images,
            freezeHeaderRows = 3,
            outputStream = outputStream
        )
        return images.size
    }

    private fun resolveStatusStyle(rawStatus: String, isZebra: Boolean): XlsxStyle {
        val norm = rawStatus.trim().lowercase()
        return when {
            norm == "open" || norm.contains("critical") || norm.contains("overdue") -> XlsxStyle.STATUS_OPEN_RED
            norm.contains("progress") || norm.contains("wip") || norm.contains("pending") || norm.contains("medium") -> XlsxStyle.STATUS_WIP_YELLOW
            norm == "closed" || norm.contains("verified") || norm.contains("completed") || norm.contains("resolved") -> XlsxStyle.STATUS_CLOSED_GREEN
            else -> if (isZebra) XlsxStyle.DATA_ZEBRA_CENTER else XlsxStyle.DATA_CENTER
        }
    }

    /**
     * Core OOXML .xlsx writer supporting arbitrary merges, formulas, custom borders, and embedded JPEG images.
     */
    fun writeWorkbook(
        sheetTitle: String,
        colWidths: List<Double>,
        rows: List<XlsxRow>,
        merges: List<XlsxMerge>,
        images: List<XlsxEmbeddedImage> = emptyList(),
        freezeHeaderRows: Int = 3,
        outputStream: OutputStream
    ) {
        val colCount = colWidths.size.coerceAtLeast(1)
        val maxRow = max(rows.maxOfOrNull { it.rowNumber } ?: 1, merges.maxOfOrNull { it.endRow } ?: 1)

        // Build row lookup & ensure every covered merged cell receives explicit border styling
        val rowCellsByRow = linkedMapOf<Int, MutableMap<Int, XlsxCell>>()
        val rowHeightByRow = linkedMapOf<Int, Double>()

        rows.forEach { row ->
            rowHeightByRow[row.rowNumber] = row.heightPt
            val map = rowCellsByRow.getOrPut(row.rowNumber) { linkedMapOf() }
            row.cells.forEach { cell -> map[cell.colIndex] = cell }
        }

        merges.forEach { m ->
            for (r in m.startRow..m.endRow) {
                val map = rowCellsByRow.getOrPut(r) { linkedMapOf() }
                if (!rowHeightByRow.containsKey(r)) rowHeightByRow[r] = 22.0
                for (c in m.startCol..m.endCol) {
                    if (!map.containsKey(c)) {
                        map[c] = XlsxCell(c, XlsxCellValue.Blank, m.borderStyle)
                    }
                }
            }
        }

        val hasImages = images.isNotEmpty()
        val dimensionRef = "A1:${colName(colCount - 1)}$maxRow"

        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append(
                """<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" """ +
                    """xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">"""
            )
            append("""<sheetPr><pageSetUpPr fitToPage="1"/></sheetPr>""")
            append("""<dimension ref="$dimensionRef"/>""")
            append("""<sheetViews><sheetView tabSelected="1" workbookViewId="0">""")
            if (freezeHeaderRows > 0) {
                val topLeft = "A${freezeHeaderRows + 1}"
                append("""<pane ySplit="$freezeHeaderRows" topLeftCell="$topLeft" activePane="bottomLeft" state="frozen"/>""")
            }
            append("""</sheetView></sheetViews>""")
            append("""<sheetFormatPr defaultRowHeight="20"/>""")

            // Explicit column widths
            append("<cols>")
            colWidths.forEachIndexed { idx, w ->
                val col1 = idx + 1
                val safeW = String.format(java.util.Locale.US, "%.2f", w.coerceIn(5.0, 60.0))
                append("""<col min="$col1" max="$col1" width="$safeW" customWidth="1"/>""")
            }
            append("</cols>")

            // Sheet data rows in strictly ascending row & column order
            append("<sheetData>")
            rowCellsByRow.keys.sorted().forEach { rNum ->
                val ht = rowHeightByRow[rNum] ?: 22.0
                val htStr = String.format(java.util.Locale.US, "%.1f", ht.coerceIn(15.0, 260.0))
                append("""<row r="$rNum" ht="$htStr" customHeight="1">""")
                val cellMap = rowCellsByRow[rNum].orEmpty()
                cellMap.keys.sorted().forEach { cIdx ->
                    val cell = cellMap[cIdx] ?: return@forEach
                    val ref = cellRef(rNum, cIdx)
                    val sId = cell.style.id
                    when (val v = cell.value) {
                        is XlsxCellValue.Blank -> {
                            append("""<c r="$ref" s="$sId"/>""")
                        }
                        is XlsxCellValue.Text -> {
                            append("""<c r="$ref" s="$sId" t="inlineStr"><is><t xml:space="preserve">${escXml(v.value)}</t></is></c>""")
                        }
                        is XlsxCellValue.Integer -> {
                            append("""<c r="$ref" s="$sId"><v>${v.value}</v></c>""")
                        }
                        is XlsxCellValue.Decimal -> {
                            val numStr = if (v.value == v.value.toLong().toDouble()) {
                                v.value.toLong().toString()
                            } else {
                                String.format(java.util.Locale.US, "%.2f", v.value)
                            }
                            append("""<c r="$ref" s="$sId"><v>$numStr</v></c>""")
                        }
                        is XlsxCellValue.Formula -> {
                            val cachedStr = if (v.cachedValue == v.cachedValue.toLong().toDouble()) {
                                v.cachedValue.toLong().toString()
                            } else {
                                String.format(java.util.Locale.US, "%.2f", v.cachedValue)
                            }
                            append("""<c r="$ref" s="$sId"><f>${escXml(v.formula)}</f><v>$cachedStr</v></c>""")
                        }
                    }
                }
                append("</row>")
            }
            append("</sheetData>")

            if (merges.isNotEmpty()) {
                append("""<mergeCells count="${merges.size}">""")
                merges.forEach { m ->
                    val range = "${cellRef(m.startRow, m.startCol)}:${cellRef(m.endRow, m.endCol)}"
                    append("""<mergeCell ref="$range"/>""")
                }
                append("</mergeCells>")
            }

            append("""<pageMargins left="0.3" right="0.3" top="0.4" bottom="0.4" header="0.2" footer="0.2"/>""")
            append("""<pageSetup paperSize="9" orientation="landscape" fitToWidth="1" fitToHeight="0"/>""")

            if (hasImages) {
                append("""<drawing r:id="rId1"/>""")
            }

            append("</worksheet>")
        }

        val cleanedTab = sheetTitle
            .replace(Regex("[\\\\/?*\\[\\]:]+"), " ")
            .trim()
            .take(30)
            .ifBlank { "Sheet1" }

        val hasPng = images.any { isPngBytes(it.jpegBytes) }
        val hasJpg = images.any { !isPngBytes(it.jpegBytes) }

        val contentTypesXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
            append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
            append("""<Default Extension="xml" ContentType="application/xml"/>""")
            if (hasJpg) {
                append("""<Default Extension="jpg" ContentType="image/jpeg"/>""")
                append("""<Default Extension="jpeg" ContentType="image/jpeg"/>""")
            }
            if (hasPng) {
                append("""<Default Extension="png" ContentType="image/png"/>""")
            }
            append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
            append("""<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
            append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
            if (hasImages) {
                append("""<Override PartName="/xl/drawings/drawing1.xml" ContentType="application/vnd.openxmlformats-officedocument.drawing+xml"/>""")
            }
            append("""</Types>""")
        }

        ZipOutputStream(outputStream).use { zos ->
            fun putText(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            fun putBytes(name: String, bytes: ByteArray) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }

            putText("[Content_Types].xml", contentTypesXml)
            putText(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
                    """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
                    """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
                    """</Relationships>"""
            )
            putText(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
                    """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""" +
                    """<sheets><sheet name="${escXml(cleanedTab)}" sheetId="1" r:id="rId1"/></sheets>""" +
                    """</workbook>"""
            )
            putText(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
                    """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
                    """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>""" +
                    """<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""" +
                    """</Relationships>"""
            )
            putText("xl/styles.xml", buildStylesXml())
            putText("xl/worksheets/sheet1.xml", sheetXml)

            if (hasImages) {
                putText(
                    "xl/worksheets/_rels/sheet1.xml.rels",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
                        """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
                        """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/drawing" Target="../drawings/drawing1.xml"/>""" +
                        """</Relationships>"""
                )

                val drawingRelsXml = buildString {
                    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                    append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
                    images.forEachIndexed { idx, img ->
                        val n = idx + 1
                        val ext = if (isPngBytes(img.jpegBytes)) "png" else "jpg"
                        append("""<Relationship Id="rId$n" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/image$n.$ext"/>""")
                    }
                    append("""</Relationships>""")
                }

                val drawingXml = buildDrawingXml(images)
                putText("xl/drawings/drawing1.xml", drawingXml)
                putText("xl/drawings/_rels/drawing1.xml.rels", drawingRelsXml)

                images.forEachIndexed { idx, img ->
                    val ext = if (isPngBytes(img.jpegBytes)) "png" else "jpg"
                    putBytes("xl/media/image${idx + 1}.$ext", img.jpegBytes)
                }
            }
        }
    }

    private fun buildDrawingXml(images: List<XlsxEmbeddedImage>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append(
            """<xdr:wsDr xmlns:xdr="http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing" """ +
                """xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" """ +
                """xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">"""
        )
        images.forEachIndexed { idx, img ->
            val n = idx + 1
            val col0 = img.colIndex
            val row0 = (img.rowNumber - 1).coerceAtLeast(0)

            // Convert cell width (chars) and height (pt) into OOXML EMUs with crisp inner padding
            val cellWidthPx = (img.colWidthChars * 7.0 + 5.0).coerceAtLeast(64.0)
            val cellWidthEmu = (cellWidthPx * 9525.0).roundToLong()
            val cellHeightEmu = (img.rowHeightPt * 12700.0).roundToLong()
            val padEmu = 47625L // ~5px crisp inset from cell borders
            val bottomReserveEmu = (img.reserveBottomLabelPt * 12700.0).roundToLong()

            val availW = (cellWidthEmu - padEmu * 2L).coerceAtLeast(190500L)
            val availH = (cellHeightEmu - padEmu * 2L - bottomReserveEmu).coerceAtLeast(190500L)

            val dims = if (img.imageWidthPx > 0 && img.imageHeightPx > 0) {
                img.imageWidthPx to img.imageHeightPx
            } else {
                readImageDimensionsPx(img.jpegBytes)
            }

            val (imgW, imgH) = if (dims != null && dims.first > 0 && dims.second > 0) {
                val aspect = dims.first.toDouble() / dims.second.toDouble()
                val boxAspect = availW.toDouble() / availH.toDouble()
                if (aspect >= boxAspect) {
                    val w = availW
                    val h = (availW.toDouble() / aspect).roundToLong().coerceIn(95250L, availH)
                    w to h
                } else {
                    val h = availH
                    val w = (availH.toDouble() * aspect).roundToLong().coerceIn(95250L, availW)
                    w to h
                }
            } else {
                availW to availH
            }

            val fromColOff = padEmu + ((availW - imgW) / 2L).coerceAtLeast(0L)
            val toColOff = fromColOff + imgW
            val fromRowOff = padEmu + ((availH - imgH) / 2L).coerceAtLeast(0L)
            val toRowOff = fromRowOff + imgH

            // Canonical Microsoft Excel twoCellAnchor WITH mandatory <a:xfrm> so Excel Mobile,
            // Google Sheets, WPS Office, and LibreOffice all render the embedded photo visibly.
            append("""<xdr:twoCellAnchor editAs="oneCell">""")
            append("""<xdr:from><xdr:col>$col0</xdr:col><xdr:colOff>$fromColOff</xdr:colOff><xdr:row>$row0</xdr:row><xdr:rowOff>$fromRowOff</xdr:rowOff></xdr:from>""")
            append("""<xdr:to><xdr:col>$col0</xdr:col><xdr:colOff>$toColOff</xdr:colOff><xdr:row>$row0</xdr:row><xdr:rowOff>$toRowOff</xdr:rowOff></xdr:to>""")
            append("""<xdr:pic>""")
            append("""<xdr:nvPicPr><xdr:cNvPr id="${n + 1}" name="Photo $n" descr="Site Photo $n"/><xdr:cNvPicPr><a:picLocks noChangeAspect="1"/></xdr:cNvPicPr></xdr:nvPicPr>""")
            append("""<xdr:blipFill><a:blip r:embed="rId$n" cstate="print"/><a:srcRect/><a:stretch><a:fillRect/></a:stretch></xdr:blipFill>""")
            append("""<xdr:spPr><a:xfrm><a:off x="$fromColOff" y="$fromRowOff"/><a:ext cx="$imgW" cy="$imgH"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></xdr:spPr>""")
            append("""</xdr:pic>""")
            append("""<xdr:clientData/>""")
            append("""</xdr:twoCellAnchor>""")
        }
        append("""</xdr:wsDr>""")
    }

    private fun buildStylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="6">
    <font><sz val="10"/><color rgb="FF111827"/><name val="Calibri"/></font>
    <font><b/><sz val="12"/><color rgb="FF000000"/><name val="Calibri"/></font>
    <font><b/><sz val="10"/><color rgb="FF000000"/><name val="Calibri"/></font>
    <font><b/><sz val="10"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><i/><sz val="9"/><color rgb="FF475569"/><name val="Calibri"/></font>
    <font><b/><sz val="10"/><color rgb="FF044E39"/><name val="Calibri"/></font>
  </fonts>
  <fills count="11">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFD9E1F2"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF8E4E4"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFF0000"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFFFF00"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF00B050"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFFFFFF"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFE6F4EE"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF8FAFC"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF044E39"/><bgColor indexed="64"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FF000000"/></left>
      <right style="thin"><color rgb="FF000000"/></right>
      <top style="thin"><color rgb="FF000000"/></top>
      <bottom style="thin"><color rgb="FF000000"/></bottom>
      <diagonal/>
    </border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="16">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="2" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="2" fillId="7" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="2" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="2" fillId="5" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="2" fillId="6" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="2" fillId="7" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="0" fillId="7" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="0" fillId="7" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="4" fillId="7" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="bottom" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="3" fillId="10" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="5" fillId="8" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="0" fillId="9" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="0" fillId="9" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="5" fillId="8" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
  </cellXfs>
</styleSheet>"""

    fun escXml(s: String): String {
        val sb = StringBuilder(s.length + 16)
        for (ch in s) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                '\t', '\n', '\r' -> sb.append(ch)
                else -> {
                    val code = ch.code
                    if (code >= 0x20 && code != 0xFFFE && code != 0xFFFF) {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }
}
