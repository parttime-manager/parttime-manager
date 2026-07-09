package com.ptmanager.backend.modules.notice.application

import com.ptmanager.backend.common.orNotFound
import com.ptmanager.backend.modules.identity.api.Accounts
import com.ptmanager.backend.modules.identity.api.WorkplaceAccessGuard
import com.ptmanager.backend.modules.notice.adapter.out.persistence.NoticeAttachmentRepository
import com.ptmanager.backend.modules.notice.adapter.out.persistence.NoticeRepository
import com.ptmanager.backend.modules.notice.application.port.out.StorageService
import com.ptmanager.backend.modules.notice.domain.Notice
import com.ptmanager.backend.modules.notice.domain.NoticeAttachment
import com.ptmanager.backend.modules.notification.api.NotificationType
import com.ptmanager.backend.modules.notification.api.Notifications
import java.time.Instant
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class NoticeService(
    private val noticeRepository: NoticeRepository,
    private val noticeAttachmentRepository: NoticeAttachmentRepository,
    private val accounts: Accounts,
    private val notificationService: Notifications,
    private val storageService: StorageService,
    private val accessGuard: WorkplaceAccessGuard,
) {

    fun findByWorkplace(workplaceId: Long, pageable: Pageable): Page<NoticeResponse> {
        accessGuard.requireMemberOf(workplaceId)
        val page = noticeRepository.findByWorkplaceIdOrderByCreatedAtDesc(workplaceId, pageable)
        val notices = page.content

        val authorNames = accounts.namesOf(notices.map { it.authorId })
        val attachmentsByNotice = noticeAttachmentRepository
            .findByNoticeIdIn(notices.mapNotNull { it.id })
            .groupBy { it.noticeId }

        return page.map {
            toResponse(it, authorNames[it.authorId], attachmentsByNotice[it.id] ?: emptyList())
        }
    }

    fun findById(id: Long): NoticeResponse {
        val notice = getNotice(id)
        val attachments = notice.id?.let { noticeAttachmentRepository.findByNoticeId(it) } ?: emptyList()
        return toResponse(notice, accounts.nameOf(notice.authorId), attachments)
    }

    @Transactional
    fun create(
        workplaceId: Long,
        authorId: Long,
        title: String,
        body: String,
        attachmentUrls: List<String>,
    ): NoticeResponse {
        accessGuard.requireMemberOf(workplaceId)
        require(attachmentUrls.all(storageService::accepts)) { "저장소에서 발급된 첨부 URL을 사용해 주세요." }
        val notice = noticeRepository.save(
            Notice(workplaceId = workplaceId, authorId = authorId, title = title, body = body),
        )
        val attachments = attachmentUrls.map { url ->
            noticeAttachmentRepository.save(NoticeAttachment(noticeId = notice.id!!, fileUrl = url))
        }

        // 같은 매장 직원들에게 새 공지 알림 (작성자 제외)
        val recipients = accounts.members(workplaceId)
            .mapNotNull { it.id }
            .filter { it != authorId }
        notificationService.notifyAll(
            recipients,
            NotificationType.NOTICE,
            "새 공지가 등록되었습니다: $title",
            targetType = "NOTICE",
            targetId = notice.id,
        )
        return toResponse(notice, accounts.nameOf(authorId), attachments)
    }

    @Transactional
    fun delete(id: Long) {
        val notice = getNotice(id)
        // 첨부를 먼저 제거한다. (plain FK라 DB 캐스케이드에 의존하지 않고 앱에서 정리)
        noticeAttachmentRepository.deleteByNoticeId(notice.id!!)
        noticeRepository.delete(notice)
    }

    /** 첨부 파일을 스토리지에 올리고 접근 URL을 담은 (비영속) NoticeAttachment 를 반환한다. */
    fun uploadAttachment(file: UploadFile): NoticeAttachment =
        NoticeAttachment(fileUrl = storageService.store(file), createdAt = Instant.now())

    fun hasUnread(workplaceId: Long, userId: Long): Boolean {
        accessGuard.requireMemberOf(workplaceId)
        val latest = noticeRepository.findFirstByWorkplaceIdOrderByCreatedAtDesc(workplaceId)
            ?: return false
        val user = accounts.find(userId)
            ?: throw NoSuchElementException("User not found.")
        val lastRead = user.lastReadNoticeAt ?: return true
        val latestCreatedAt = latest.createdAt ?: return false
        return latestCreatedAt.isAfter(lastRead)
    }

    @Transactional
    fun markRead(userId: Long) {
        accounts.markNoticesRead(userId, Instant.now())
    }

    private fun getNotice(id: Long): Notice {
        val notice = noticeRepository.findById(id)
            .orNotFound("Notice not found.")
        accessGuard.requireMemberOf(notice.workplaceId)
        return notice
    }

    private fun toResponse(
        notice: Notice,
        authorName: String?,
        attachments: List<NoticeAttachment>,
    ): NoticeResponse =
        NoticeResponse(
            id = notice.id,
            workplaceId = notice.workplaceId,
            authorId = notice.authorId,
            authorName = authorName,
            title = notice.title,
            body = notice.body,
            attachments = attachments.filter { storageService.accepts(it.fileUrl) }.map(NoticeAttachmentResponse::from),
            createdAt = notice.createdAt,
        )
}
