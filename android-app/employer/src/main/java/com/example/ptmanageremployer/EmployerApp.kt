package com.example.ptmanageremployer

import com.example.ptmanageremployer.data.XlsxWorkbookExporter
import com.example.ptmanageremployer.domain.EmployerDeps

class EmployerApp : App() {
    override fun onCreate() {
        super.onCreate()
        EmployerDeps.workbookExporter = XlsxWorkbookExporter
    }
}
