package com.example.ptmanageremployer.domain

import com.example.ptmanageremployer.domain.model.PayrollSummary
import com.example.ptmanageremployer.domain.model.ShiftDto
import java.io.OutputStream

fun interface WorkbookExporter {
    fun export(out: OutputStream, report: PayrollSummary, shifts: List<ShiftDto>, values: Map<String, String>)
}

object EmployerDeps {
    @Volatile
    lateinit var workbookExporter: WorkbookExporter
}
