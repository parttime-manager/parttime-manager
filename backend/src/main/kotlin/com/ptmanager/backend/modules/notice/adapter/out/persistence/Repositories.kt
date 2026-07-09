package com.ptmanager.backend.modules.notice.adapter.out.persistence

import com.ptmanager.backend.modules.notice.domain.Notice
import com.ptmanager.backend.modules.notice.domain.NoticeAttachment
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository

interface NoticeRepository : JpaRepository<Notice, Long> {

    fun findByWorkplaceIdOrderByCreatedAtDesc(workplaceId: Long, pageable: Pageable): Page<Notice>

    fun findFirstByWorkplaceIdOrderByCreatedAtDesc(workplaceId: Long): Notice?
}

interface NoticeAttachmentRepository : JpaRepository<NoticeAttachment, Long> {

    fun findByNoticeId(noticeId: Long): List<NoticeAttachment>

    fun findByNoticeIdIn(noticeIds: Collection<Long>): List<NoticeAttachment>

    fun deleteByNoticeId(noticeId: Long)
}
