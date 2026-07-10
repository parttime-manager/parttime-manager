package com.ptmanager.backend.modules.notice.adapter.out.persistence

import com.ptmanager.backend.modules.notice.application.port.out.NoticeAttachmentPort
import com.ptmanager.backend.modules.notice.application.port.out.NoticePort
import com.ptmanager.backend.modules.notice.domain.Notice
import com.ptmanager.backend.modules.notice.domain.NoticeAttachment
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Component

interface NoticeRepository : JpaRepository<Notice, Long> {

    fun findByWorkplaceIdOrderByCreatedAtDesc(workplaceId: Long, pageable: Pageable): Page<Notice>

    fun findFirstByWorkplaceIdOrderByCreatedAtDesc(workplaceId: Long): Notice?
}

interface NoticeAttachmentRepository : JpaRepository<NoticeAttachment, Long> {

    fun findByNoticeId(noticeId: Long): List<NoticeAttachment>

    fun findByNoticeIdIn(noticeIds: Collection<Long>): List<NoticeAttachment>

    fun deleteByNoticeId(noticeId: Long)
}

@Component
class NoticePersistenceAdapter(private val repo: NoticeRepository) : NoticePort {
    override fun findById(id: Long) = repo.findById(id)
    override fun save(entity: Notice) = repo.save(entity)
    override fun delete(entity: Notice) = repo.delete(entity)
    override fun findByWorkplaceIdOrderByCreatedAtDesc(workplaceId: Long, pageable: Pageable) =
        repo.findByWorkplaceIdOrderByCreatedAtDesc(workplaceId, pageable)
    override fun findFirstByWorkplaceIdOrderByCreatedAtDesc(workplaceId: Long) =
        repo.findFirstByWorkplaceIdOrderByCreatedAtDesc(workplaceId)
}

@Component
class NoticeAttachmentPersistenceAdapter(private val repo: NoticeAttachmentRepository) : NoticeAttachmentPort {
    override fun save(entity: NoticeAttachment) = repo.save(entity)
    override fun findByNoticeId(noticeId: Long) = repo.findByNoticeId(noticeId)
    override fun findByNoticeIdIn(noticeIds: Collection<Long>) = repo.findByNoticeIdIn(noticeIds)
    override fun deleteByNoticeId(noticeId: Long) = repo.deleteByNoticeId(noticeId)
}
