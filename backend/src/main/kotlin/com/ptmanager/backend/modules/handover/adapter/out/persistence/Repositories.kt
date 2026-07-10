package com.ptmanager.backend.modules.handover.adapter.out.persistence

import com.ptmanager.backend.modules.handover.application.port.out.HandoverNotePort
import com.ptmanager.backend.modules.handover.domain.HandoverCategory
import com.ptmanager.backend.modules.handover.domain.HandoverNote
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Component

interface HandoverNoteRepository : JpaRepository<HandoverNote, Long> {

    fun findByWorkplaceIdOrderByCreatedAtDesc(workplaceId: Long): List<HandoverNote>

    fun findByWorkplaceIdAndCategoryOrderByCreatedAtDesc(
        workplaceId: Long,
        category: HandoverCategory,
    ): List<HandoverNote>
}

@Component
class HandoverNotePersistenceAdapter(private val repo: HandoverNoteRepository) : HandoverNotePort {
    override fun findById(id: Long) = repo.findById(id)
    override fun save(entity: HandoverNote) = repo.save(entity)
    override fun delete(entity: HandoverNote) = repo.delete(entity)
    override fun findByWorkplaceIdOrderByCreatedAtDesc(workplaceId: Long) =
        repo.findByWorkplaceIdOrderByCreatedAtDesc(workplaceId)
    override fun findByWorkplaceIdAndCategoryOrderByCreatedAtDesc(workplaceId: Long, category: HandoverCategory) =
        repo.findByWorkplaceIdAndCategoryOrderByCreatedAtDesc(workplaceId, category)
}
