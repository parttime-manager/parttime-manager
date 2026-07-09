package com.ptmanager.backend.modules.identity.api

import java.time.Instant
import java.time.LocalDate

data class WageRate(val effectiveFrom: LocalDate, val hourlyWage: Int)

fun List<WageRate>?.wageOn(date: LocalDate, fallback: Int): Int =
    this?.firstOrNull { it.effectiveFrom <= date }?.hourlyWage ?: fallback

data class UserResponse(
    val id: Long?,
    val email: String,
    val name: String,
    val role: UserRole,
    val workplaceId: Long?,
    val hourlyWage: Int,
    val lastReadNoticeAt: Instant?,
    val createdAt: Instant?,
    val updatedAt: Instant?,
) {
    companion object
}

interface WorkplaceAccessGuard {
    fun currentUserId(): Long
    fun currentWorkplaceId(): Long
    fun requireMemberOf(workplaceId: Long)
}

interface Accounts {
    fun find(id: Long): UserResponse?
    fun lock(id: Long): UserResponse?
    fun profiles(ids: Iterable<Long>): List<UserResponse>
    fun members(workplaceId: Long, role: UserRole? = null): List<UserResponse>
    fun nameOf(id: Long): String? = find(id)?.name
    fun namesOf(ids: Collection<Long>): Map<Long?, String> =
        profiles(ids.distinct()).associate { it.id to it.name }

    fun assign(userId: Long, workplaceId: Long)
    fun remove(workplaceId: Long, userId: Long)
    fun wages(workplaceId: Long, ids: Collection<Long>): Map<Long, List<WageRate>>
    fun changeWage(workplaceId: Long, userId: Long, hourlyWage: Int): UserResponse
    fun markNoticesRead(userId: Long, at: Instant)
}
