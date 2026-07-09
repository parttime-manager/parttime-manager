package com.ptmanager.backend.modules.handover.application

import com.ptmanager.backend.common.BusinessError
import com.ptmanager.backend.common.BusinessException
import com.ptmanager.backend.common.orNotFound
import com.ptmanager.backend.modules.handover.adapter.out.persistence.HandoverNoteRepository
import com.ptmanager.backend.modules.handover.domain.HandoverCategory
import com.ptmanager.backend.modules.handover.domain.HandoverNote
import com.ptmanager.backend.modules.identity.api.Accounts
import com.ptmanager.backend.modules.identity.api.WorkplaceAccessGuard
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class HandoverService(
    private val handoverNoteRepository: HandoverNoteRepository,
    private val accounts: Accounts,
    private val accessGuard: WorkplaceAccessGuard,
) {

    /** 매장의 인수인계 노트를 최신순으로. category 가 있으면 해당 분류만. */
    fun findByWorkplace(workplaceId: Long, category: HandoverCategory?): List<HandoverResponse> {
        accessGuard.requireMemberOf(workplaceId)
        val notes = if (category == null) {
            handoverNoteRepository.findByWorkplaceIdOrderByCreatedAtDesc(workplaceId)
        } else {
            handoverNoteRepository.findByWorkplaceIdAndCategoryOrderByCreatedAtDesc(workplaceId, category)
        }
        val authorNames = accounts.namesOf(notes.map { it.authorId })
        return notes.map { toResponse(it, authorNames[it.authorId]) }
    }

    @Transactional
    fun create(
        workplaceId: Long,
        authorId: Long,
        category: HandoverCategory,
        title: String,
        content: String,
    ): HandoverResponse {
        accessGuard.requireMemberOf(workplaceId)
        val note = handoverNoteRepository.save(
            HandoverNote(
                workplaceId = workplaceId,
                authorId = authorId,
                category = category,
                title = title,
                content = content,
            ),
        )
        return toResponse(note, accounts.nameOf(authorId))
    }

    @Transactional
    fun delete(id: Long) {
        val note = handoverNoteRepository.findById(id).orNotFound("Handover note not found.")
        accessGuard.requireMemberOf(note.workplaceId)
        // 본인이 쓴 노트만 삭제할 수 있다.
        if (note.authorId != accessGuard.currentUserId()) {
            throw BusinessException(BusinessError.ACCESS_DENIED, "본인이 작성한 노트만 삭제할 수 있습니다.")
        }
        handoverNoteRepository.delete(note)
    }

    private fun toResponse(note: HandoverNote, authorName: String?): HandoverResponse =
        HandoverResponse(
            id = note.id,
            workplaceId = note.workplaceId,
            authorId = note.authorId,
            authorName = authorName,
            category = note.category,
            title = note.title,
            content = note.content,
            createdAt = note.createdAt,
        )
}
