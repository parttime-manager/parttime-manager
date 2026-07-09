package com.ptmanager.backend.modules.workplace.api

interface Workplaces {
    fun nameOf(id: Long): String?
    fun exists(id: Long): Boolean
    fun verifyQr(workplaceId: Long, token: String)
}
