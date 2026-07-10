package com.ptmanager.backend.modules.swap.application.port.out

import com.ptmanager.backend.modules.swap.domain.SwapApplication
import com.ptmanager.backend.modules.swap.domain.SwapRequest
import com.ptmanager.backend.modules.swap.domain.SwapRequestStatus
import java.util.Optional

interface SwapRequestPort {
    fun findById(id: Long): Optional<SwapRequest>
    fun findAllById(ids: Iterable<Long>): List<SwapRequest>
    fun save(entity: SwapRequest): SwapRequest
    fun deleteAll(entities: Iterable<SwapRequest>)
    fun findByWorkplaceIdOrderByCreatedAtDesc(workplaceId: Long): List<SwapRequest>
    fun findByShiftId(shiftId: Long): List<SwapRequest>
    fun existsByShiftIdAndStatus(shiftId: Long, status: SwapRequestStatus): Boolean
    fun markApproved(
        id: Long,
        applicantId: Long,
        newStatus: SwapRequestStatus,
        expectedStatus: SwapRequestStatus,
    ): Int
    fun markStatus(id: Long, newStatus: SwapRequestStatus, expectedStatus: SwapRequestStatus): Int
}

interface SwapApplicationPort {
    fun save(entity: SwapApplication): SwapApplication
    fun findBySwapRequestId(swapRequestId: Long): List<SwapApplication>
    fun findByApplicantIdOrderByCreatedAtDesc(applicantId: Long): List<SwapApplication>
    fun existsBySwapRequestIdAndApplicantId(swapRequestId: Long, applicantId: Long): Boolean
    fun deleteBySwapRequestIdIn(swapRequestIds: Collection<Long>)
}
