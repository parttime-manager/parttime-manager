package com.ptmanager.backend.modules.notice.application.port.out

import com.ptmanager.backend.modules.notice.domain.Notice
import com.ptmanager.backend.modules.notice.domain.NoticeAttachment
import java.util.Optional
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable

interface NoticePort {
    fun findById(id: Long): Optional<Notice>
    fun save(entity: Notice): Notice
    fun delete(entity: Notice)
    fun findByWorkplaceIdOrderByCreatedAtDesc(workplaceId: Long, pageable: Pageable): Page<Notice>
    fun findFirstByWorkplaceIdOrderByCreatedAtDesc(workplaceId: Long): Notice?
}

interface NoticeAttachmentPort {
    fun save(entity: NoticeAttachment): NoticeAttachment
    fun findByNoticeId(noticeId: Long): List<NoticeAttachment>
    fun findByNoticeIdIn(noticeIds: Collection<Long>): List<NoticeAttachment>
    fun deleteByNoticeId(noticeId: Long)
}
