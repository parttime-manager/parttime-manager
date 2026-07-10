package com.ptmanager.backend.modules.handover.application.port.out

import com.ptmanager.backend.modules.handover.domain.HandoverCategory
import com.ptmanager.backend.modules.handover.domain.HandoverNote
import java.util.Optional

interface HandoverNotePort {
    fun findById(id: Long): Optional<HandoverNote>
    fun save(entity: HandoverNote): HandoverNote
    fun delete(entity: HandoverNote)
    fun findByWorkplaceIdOrderByCreatedAtDesc(workplaceId: Long): List<HandoverNote>
    fun findByWorkplaceIdAndCategoryOrderByCreatedAtDesc(
        workplaceId: Long,
        category: HandoverCategory,
    ): List<HandoverNote>
}
