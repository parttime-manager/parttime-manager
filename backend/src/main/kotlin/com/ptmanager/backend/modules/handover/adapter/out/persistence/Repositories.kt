package com.ptmanager.backend.modules.handover.adapter.out.persistence

import com.ptmanager.backend.modules.handover.domain.HandoverCategory
import com.ptmanager.backend.modules.handover.domain.HandoverNote
import org.springframework.data.jpa.repository.JpaRepository

interface HandoverNoteRepository : JpaRepository<HandoverNote, Long> {

    fun findByWorkplaceIdOrderByCreatedAtDesc(workplaceId: Long): List<HandoverNote>

    fun findByWorkplaceIdAndCategoryOrderByCreatedAtDesc(
        workplaceId: Long,
        category: HandoverCategory,
    ): List<HandoverNote>
}
