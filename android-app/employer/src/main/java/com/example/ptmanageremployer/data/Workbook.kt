package com.example.ptmanageremployer.data

import com.example.ptmanageremployer.domain.WorkbookExporter
import com.example.ptmanageremployer.domain.model.*
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object XlsxWorkbookExporter : WorkbookExporter {
    override fun export(out: OutputStream, report: PayrollSummary, shifts: List<ShiftDto>, values: Map<String, String>) =
        writeWorkbook(out, report, shifts, values)
}

internal fun writeWorkbook(out: OutputStream, report: PayrollSummary, shifts: List<ShiftDto>, values: Map<String, String>) {
    val sheets = listOf("운영", "급여", "근태", "시간대 매출")
    val rel = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    val main = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    val mime = "application/vnd.openxmlformats-officedocument.spreadsheetml"
    val links = "http://schemas.openxmlformats.org/package/2006/relationships"
    ZipOutputStream(out).use { zip ->
        fun xml(text: String) = zip.write(text.toByteArray())
        fun entry(name: String, text: String) {
            zip.putNextEntry(ZipEntry(name))
            xml(text)
        }
        val ids = 1..sheets.size
        entry("[Content_Types].xml", """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
            <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
            <Override PartName="/xl/workbook.xml" ContentType="$mime.sheet.main+xml"/>""")
        ids.forEach { xml("""<Override PartName="/xl/worksheets/sheet$it.xml" ContentType="$mime.worksheet+xml"/>""") }
        xml("</Types>")
        entry("_rels/.rels", """<Relationships xmlns="$links"><Relationship Id="rId1" Type="$rel/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
        entry("xl/workbook.xml", """<workbook xmlns="$main" xmlns:r="$rel"><sheets>""")
        ids.forEach { xml("""<sheet name="${sheets[it - 1]}" sheetId="$it" r:id="rId$it"/>""") }
        xml("</sheets></workbook>")
        entry("xl/_rels/workbook.xml.rels", """<Relationships xmlns="$links">""")
        ids.forEach { xml("""<Relationship Id="rId$it" Type="$rel/worksheet" Target="worksheets/sheet$it.xml"/>""") }
        xml("</Relationships>")
        fun sheet(id: Int, vararg headers: String) {
            entry("xl/worksheets/sheet$id.xml", """<worksheet xmlns="$main"><cols><col min="1" max="${headers.size}" width="24" customWidth="1"/></cols><sheetData>""")
            row(::xml, *headers)
        }
        val end = "</sheetData></worksheet>"
        sheet(1, "매장 ID", "월", "예산", "누적 매출", "총 인건비(초안 포함)", "완료 인건비", "완료 인건비율(%)")
        val sales = values["sales"]?.toLongOrNull()
        row(::xml, report.workplaceId, report.yearMonth, values["budget"]?.toLongOrNull(), sales,
            report.totalAmount, report.actualAmount, sales?.let(report::laborPercent))
        xml(end)
        sheet(2, "직원 ID", "성명", "현재 시급", "산정 분(편성 포함)", "예상 급여(초안 포함)")
        report.items.forEach { row(::xml, it.employeeId, it.employeeName, it.hourlyWage, it.workedMinutes, it.amount) }
        xml(end)
        sheet(3, "직원 ID", "성명", "근무일", "시작", "종료", "출근(ISO)", "퇴근(ISO)", "근태", "발행 여부")
        shifts.forEach {
            row(::xml, it.employeeId, it.employeeName, it.workDate, it.startTime, it.endTime,
                it.checkedInAt, it.checkedOutAt, it.attendanceStatus, if (it.published) "발행" else "초안")
        }
        xml(end)
        sheet(4, "날짜", "시각", "입력 예측", "실제 매출", "절대 오차")
        values.keys.filter { it.endsWith(".actual") || it.endsWith(".forecast") }
            .map { it.substringBeforeLast('.') }.toSortedSet().forEach {
                val predicted = values["$it.forecast"]?.toLong()
                val actual = values["$it.actual"]?.toLong()
                row(::xml, it.substringBefore('.'), it.substringAfter('.').toInt(), predicted, actual,
                    if (predicted != null && actual != null) kotlin.math.abs(predicted - actual) else null)
            }
        xml(end)
    }
}

private fun row(write: (String) -> Unit, vararg cells: Any?) {
    write("<row>")
    for (cell in cells) {
        if (cell is Number && cell.toString().length <= 15) write("<c><v>$cell</v></c>")
        else {
            val text = cell?.toString().orEmpty().filter { it >= ' ' && it != '\uFFFE' && it != '\uFFFF' }
                .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            write("""<c t="inlineStr"><is><t>$text</t></is></c>""")
        }
    }
    write("</row>")
}
