package com.example.data.excel

import com.example.data.model.EhsObservation
import com.example.data.model.EhsPhoto
import com.example.data.model.GoodPractice
import com.example.data.model.ObservationStatus
import com.example.data.model.ObservationType
import com.example.data.model.SiteProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

class StyledXlsxWriterTest {

    // Minimal valid Base64 JPEG header bytes for testing embedded drawing archive integrity
    private val sampleJpegBase64 = "/9j/4AAQSkZJRgABAQEASABIAAD/2wBDAP//////////////////////////////////////////////////////////////////////////////////////wgALCAABAAEBAREA/8QAFBABAAAAAAAAAAAAAAAAAAAAAP/aAAgBAQABPxA="

    @Test
    fun observationsExcelMatchesExact15ColumnTemplateWithBordersFormulasAndPhotos() {
        val site = SiteProfile(
            companyName = "iCLEAN",
            siteName = "Tata Micron Semi conductors",
            siteLocation = "Sanand"
        )
        val obs = listOf(
            EhsObservation(
                id = "obs_1",
                serialNumber = 1,
                observationDate = "2026-12-08",
                observationType = ObservationType.UNSAFE_CONDITION.storageValue,
                category = "Electrical Safety",
                areaLocation = "Cleanroom Level 2",
                description = "Loose extension cable across walkway",
                subcontractorName = "ABC Electricals",
                responsiblePerson = "Site Engineer",
                correctiveMeasure = "Routed cable overhead on insulated hooks",
                status = ObservationStatus.CLOSED.storageValue,
                complianceDate = "2026-12-08",
                reportedBy = "R H Singh Kshatri",
                remarks = "Verified & closed",
                openPhotoIds = listOf("p_open_1", "p_open_2", "p_open_3"),
                closingPhotoIds = listOf("p_close_1")
            ),
            EhsObservation(
                id = "obs_2",
                serialNumber = 2,
                observationDate = "2026-12-09",
                observationType = ObservationType.UNSAFE_ACT.storageValue,
                category = "Work at Height",
                areaLocation = "AHU Bay 3",
                description = "Harness lanyard not anchored",
                subcontractorName = "XYZ Mechanical",
                responsiblePerson = "Supervisor",
                correctiveMeasure = "Anchored full body harness to lifeline",
                status = ObservationStatus.OPEN.storageValue,
                reportedBy = "EHS Officer",
                remarks = "Immediate stoppage"
            ),
            EhsObservation(
                id = "obs_3",
                serialNumber = 3,
                observationDate = "2026-12-09",
                observationType = ObservationType.UNSAFE_CONDITION.storageValue,
                category = "Housekeeping",
                areaLocation = "Zone 7",
                description = "Scrap material near fire exit",
                subcontractorName = "Delta Infra",
                responsiblePerson = "Area Incharge",
                correctiveMeasure = "Clearing in progress",
                status = ObservationStatus.WORK_IN_PROGRESS.storageValue,
                reportedBy = "EHS Officer",
                remarks = "Follow-up at 17:00"
            )
        )
        val photos = mapOf(
            "p_open_1" to EhsPhoto(id = "p_open_1", dataBase64 = sampleJpegBase64),
            "p_close_1" to EhsPhoto(id = "p_close_1", dataBase64 = sampleJpegBase64)
        )

        val baos = ByteArrayOutputStream()
        EhsExcelAndPdfExporter.writeObservationsXlsx(
            observations = obs,
            photosById = photos,
            siteProfile = site,
            outputStream = baos
        )

        val entries = unzipEntries(baos.toByteArray())

        // 1. Verify all required OOXML parts & embedded JPEGs exist
        val expectedParts = listOf(
            "[Content_Types].xml",
            "_rels/.rels",
            "xl/workbook.xml",
            "xl/_rels/workbook.xml.rels",
            "xl/styles.xml",
            "xl/worksheets/sheet1.xml",
            "xl/worksheets/_rels/sheet1.xml.rels",
            "xl/drawings/drawing1.xml",
            "xl/drawings/_rels/drawing1.xml.rels",
            "xl/media/image1.jpg",
            "xl/media/image2.jpg"
        )
        expectedParts.forEach { part ->
            assertTrue("Missing OOXML part: $part", entries.containsKey(part))
            assertTrue("Empty OOXML part: $part", entries[part]!!.isNotEmpty())
        }

        // 2. Parse EVERY XML entry with strict namespace-aware XML parser
        val dbf = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        entries.filterKeys { it.endsWith(".xml") || it.endsWith(".rels") }.forEach { (name, bytes) ->
            val doc = dbf.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
            assertNotNull("Failed to parse XML part: $name", doc.documentElement)
        }

        // 3. Verify styles.xml has thin black borders & exact status/banner fills
        val stylesXml = entries["xl/styles.xml"]!!.toString(Charsets.UTF_8)
        assertTrue(stylesXml.contains("""<left style="thin"><color rgb="FF000000"/></left>"""))
        assertTrue(stylesXml.contains("""<bottom style="thin"><color rgb="FF000000"/></bottom>"""))
        assertTrue(stylesXml.contains("""rgb="FFD9E1F2"""")) // Light Blue Site Banner
        assertTrue(stylesXml.contains("""rgb="FFF8E4E4"""")) // Soft Pink Total Observations
        assertTrue(stylesXml.contains("""rgb="FFFF0000"""")) // Open Red
        assertTrue(stylesXml.contains("""rgb="FFFFFF00"""")) // WIP Yellow
        assertTrue(stylesXml.contains("""rgb="FF00B050"""")) // Closed Green
        assertTrue(stylesXml.contains("""applyBorder="1""""))

        // 4. Verify sheet1.xml has exact 15 columns, merges, formulas, multi-photo badge & drawing link
        val sheetXml = entries["xl/worksheets/sheet1.xml"]!!.toString(Charsets.UTF_8)
        assertTrue(sheetXml.contains("""<dimension ref="A1:O6"/>"""))
        assertTrue(sheetXml.contains("""ySplit="3""""))
        assertTrue(sheetXml.contains("""<mergeCell ref="A1:O1"/>"""))
        assertTrue(sheetXml.contains("""<mergeCell ref="A2:E2"/>"""))
        assertTrue(sheetXml.contains("""<mergeCell ref="I2:J2"/>"""))
        assertTrue(sheetXml.contains("""<mergeCell ref="N2:O2"/>"""))
        assertTrue(sheetXml.contains("Name of the Site: Tata Micron Semi conductors"))
        assertTrue(sheetXml.contains("<f>COUNTA(A4:A6)</f><v>3</v>"))
        assertTrue(sheetXml.contains("""<f>COUNTIF(M4:M6,&quot;Open&quot;)</f><v>1</v>"""))
        assertTrue(sheetXml.contains("""<f>COUNTIF(M4:M6,&quot;Work in progress&quot;)</f><v>1</v>"""))
        assertTrue(sheetXml.contains("""<f>COUNTIF(M4:M6,&quot;Closed&quot;)</f><v>1</v>"""))
        assertTrue(sheetXml.contains("Open Photo"))
        assertTrue(sheetXml.contains("Closing Photo"))
        assertTrue(sheetXml.contains("Corrective and Preventive measure"))
        assertTrue(sheetXml.contains("+2 more photos"))
        assertTrue(sheetXml.contains("""<drawing r:id="rId1"/>"""))

        // 5. Verify drawing1.xml has two valid canonical twoCellAnchor photo entries with <a:xfrm>
        val drawingXml = entries["xl/drawings/drawing1.xml"]!!.toString(Charsets.UTF_8)
        assertTrue(drawingXml.contains("<xdr:col>3</xdr:col>"))
        assertTrue(drawingXml.contains("<xdr:col>10</xdr:col>"))
        assertTrue(drawingXml.contains("""r:embed="rId1""""))
        assertTrue(drawingXml.contains("""r:embed="rId2""""))
        assertTrue(drawingXml.contains("<a:xfrm>"))
        assertTrue(drawingXml.contains("<a:ext cx="))
        assertTrue(drawingXml.contains("<a:srcRect/>"))
        assertTrue(drawingXml.contains("""cstate="print""""))
        assertEquals(false, drawingXml.contains("Off>-"))
    }

    @Test
    fun goodPracticesExcelIncludesEmbeddedPhotoAndFullBorders() {
        val site = SiteProfile(companyName = "iCLEAN", siteName = "Tata Micron", siteLocation = "Sanand")
        val practices = listOf(
            GoodPractice(
                id = "gp_1",
                serialNumber = 1,
                practiceDate = "2026-12-09",
                description = "Color-coded cable trays installed overhead",
                observedBy = "R H Singh Kshatri",
                submittedByName = "R H Singh Kshatri",
                remarks = "Shared in daily TBT",
                photoIds = listOf("missing_id", "gp_photo_1")
            )
        )
        val photos = mapOf(
            "gp_photo_1" to EhsPhoto(id = "gp_photo_1", dataBase64 = "data:image/jpeg;base64,$sampleJpegBase64")
        )
        val baos = ByteArrayOutputStream()
        val stats = EhsExcelAndPdfExporter.writeGoodPracticesXlsx(practices, photos, site, baos)
        assertEquals(1, stats.recordsExported)
        assertEquals(1, stats.photosEmbedded)

        val entries = unzipEntries(baos.toByteArray())
        assertTrue(entries.containsKey("xl/media/image1.jpg"))
        assertTrue(entries.containsKey("xl/drawings/drawing1.xml"))
        val drawingXml = entries["xl/drawings/drawing1.xml"]!!.toString(Charsets.UTF_8)
        assertTrue(drawingXml.contains("<a:xfrm>"))
        val dbf = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        entries.filterKeys { it.endsWith(".xml") || it.endsWith(".rels") }.forEach { (name, bytes) ->
            val doc = dbf.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
            assertNotNull("Failed to parse XML part: $name", doc.documentElement)
        }
    }

    @Test
    fun firstAidExcelEmbedsBeforeAndAfterPhotosWithXfrm() {
        val site = SiteProfile(companyName = "iCLEAN", siteName = "Tata Micron", siteLocation = "Sanand")
        val records = listOf(
            com.example.data.incidents.FirstAidRecord(
                id = "fa_1",
                serialNumber = 1,
                date = "2026-12-09",
                time = "10:15",
                location = "Fab Bay 1",
                injuredPersonName = "A. Verma",
                companyTeam = "Mech Team",
                workerRole = "Fitter",
                injuryType = "Cut / Laceration",
                bodyPart = "Left Finger",
                incidentDescription = "Minor sheet metal edge cut",
                treatmentGiven = "Antiseptic wash & sterile dressing",
                firstAiderName = "S. Nair",
                beforePhotoIds = listOf("fa_b1"),
                afterPhotoIds = listOf("fa_a1", "fa_a2")
            )
        )
        val photos = mapOf(
            "fa_b1" to EhsPhoto(id = "fa_b1", dataBase64 = sampleJpegBase64),
            "fa_a1" to EhsPhoto(id = "fa_a1", dataBase64 = sampleJpegBase64)
        )
        val baos = ByteArrayOutputStream()
        val stats = com.example.data.incidents.IncidentExporter.writeFirstAidXlsx(records, photos, site, baos)
        assertEquals(1, stats.recordsExported)
        assertEquals(2, stats.photosEmbedded)

        val entries = unzipEntries(baos.toByteArray())
        assertTrue(entries.containsKey("xl/media/image1.jpg"))
        assertTrue(entries.containsKey("xl/media/image2.jpg"))
        val drawingXml = entries["xl/drawings/drawing1.xml"]!!.toString(Charsets.UTF_8)
        assertTrue(drawingXml.contains("<xdr:col>15</xdr:col>"))
        assertTrue(drawingXml.contains("<xdr:col>16</xdr:col>"))
        assertTrue(drawingXml.contains("<a:xfrm>"))
        val dbf = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        entries.filterKeys { it.endsWith(".xml") || it.endsWith(".rels") }.forEach { (name, bytes) ->
            val doc = dbf.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
            assertNotNull("Failed to parse XML part: $name", doc.documentElement)
        }
    }

    private fun unzipEntries(zipBytes: ByteArray): Map<String, ByteArray> {
        val result = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                result[entry.name] = zis.readBytes()
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return result
    }
}
