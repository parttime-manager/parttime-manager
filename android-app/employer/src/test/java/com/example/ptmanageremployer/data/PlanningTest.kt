package com.example.ptmanageremployer.data

import com.example.ptmanageremployer.domain.readSales
import com.example.ptmanageremployer.domain.requiredSales
import com.example.ptmanageremployer.domain.roster
import com.example.ptmanageremployer.domain.model.*
import java.io.ByteArrayOutputStream
import java.time.*
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.*
import org.junit.Test

class PlanningTest {
    private val day = LocalDate.of(2026, 1, 1)

    @Test fun salesImportIsAtomicAndLimitedToCompletedHours() {
        fun parse(rows: String) = readSales(("\uFEFFdate,hour,sales\r\n" + rows).byteInputStream(), YearMonth.from(day), day.atTime(12, 0))
        assertEquals(mapOf("$day.9.actual" to "0"), parse("$day,09,0"))
        for (bad in listOf("$day,9,2", "$day,12,2", "$day,8,-1", "2025-12-31,8,1", "$day,2,=2", "1".repeat(65536))) {
            assertThrows(IllegalArgumentException::class.java) { parse("$day,09,10\n$bad") }
        }
    }

    @Test fun recommendationsUseWholeHoursAndBalanceProposals() {
        val shifts = listOf(ShiftDto(1, employeeId = 1, workDate = "2025-12-31", startTime = "22:00", endTime = "01:00"),
            ShiftDto(2, employeeId = 2, workDate = day.toString(), startTime = "01:30", endTime = "02:00"))
        val people = (1L..3).map { PayrollItem(it, "E$it") }
        val slots = (1L..3).associateWith { mapOf(day.toString() to "0-3") }
        val rows = roster(day, shifts, people, slots, mapOf(0 to 2L, 1 to 1L, 2 to 1L, 3 to 1L))
        assertEquals(listOf(listOf("E3"), listOf("E1"), listOf("E2"), emptyList()), rows.map { it.names })
        assertEquals(33334L, requiredSales(10000, 30))
    }

    @Test fun workbookKeepsNamesAsTextAndAllPartsParse() {
        val bytes = ByteArrayOutputStream()
        writeWorkbook(bytes, PayrollSummary(items = listOf(PayrollItem(1, "=1+2<&"))),
            listOf(ShiftDto(1, published = false)), mapOf("$day.9.actual" to "100", "$day.9.forecast" to "40"))
        val parser = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        val parts = mutableMapOf<String, String>()
        ZipInputStream(bytes.toByteArray().inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val doc = parser.parse(zip.readBytes().inputStream())
                if (entry.name == "[Content_Types].xml") {
                    val workbook = doc.getElementsByTagName("Override").item(0)
                    assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml",
                        workbook.attributes.getNamedItem("ContentType").nodeValue)
                }
                assertEquals(0, doc.getElementsByTagName("f").length)
                parts[entry.name] = doc.documentElement.textContent
            }
        }
        assertEquals(8, parts.size)
        assertTrue(parts.getValue("xl/worksheets/sheet2.xml").contains("=1+2<&"))
        assertTrue(parts.getValue("xl/worksheets/sheet3.xml").contains("초안"))
        assertTrue(parts.getValue("xl/worksheets/sheet4.xml").endsWith("60"))
    }
}
