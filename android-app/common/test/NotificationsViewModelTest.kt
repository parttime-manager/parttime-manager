package com.example.ptmanagercommon

import com.example.ptmanagercommon.domain.model.NotificationDto
import com.example.ptmanagercommon.domain.model.NotificationSettingDto
import com.example.ptmanagercommon.domain.model.NotificationSettingUpdate
import com.example.ptmanagercommon.domain.model.PageResponse
import com.example.ptmanagercommon.domain.model.RegisterDeviceTokenRequest
import com.example.ptmanagercommon.domain.model.UnreadCount
import com.example.ptmanagercommon.domain.repository.NotificationRepository
import com.example.ptmanagercommon.presentation.viewmodel.NotificationsViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class NotificationsViewModelTest {
    private class FakeNotificationRepository(
        private val onFetch: suspend () -> PageResponse<NotificationDto>,
        private val onMarkAllRead: suspend () -> Unit = {},
    ) : NotificationRepository {
        override suspend fun getNotifications(isRead: Boolean?, page: Int, size: Int) = onFetch()
        override suspend fun getNotificationUnreadCount() = UnreadCount(0)
        override suspend fun markAllNotificationsRead() = onMarkAllRead()
        override suspend fun getNotificationSetting() = NotificationSettingDto()
        override suspend fun updateNotificationSetting(body: NotificationSettingUpdate) = NotificationSettingDto()
        override suspend fun registerDeviceToken(body: RegisterDeviceTokenRequest) = Unit
        override suspend fun deleteDeviceToken(token: String) = Unit
    }

    @Test fun `successful load retains items even when read acknowledgement fails`() = runBlocking {
        var acknowledgements = 0
        val items = listOf(NotificationDto(id = 7, message = "근무 변경"))
        val model = NotificationsViewModel(
            FakeNotificationRepository(
                onFetch = { PageResponse(content = items) },
                onMarkAllRead = { acknowledgements++; throw IllegalStateException("offline") },
            ),
        )
        model.refresh()
        assertEquals(items, model.state.value.items)
        assertTrue(model.state.value.loaded)
        assertFalse(model.state.value.loading)
        assertNull(model.state.value.error)
        assertEquals(1, acknowledgements)
    }

    @Test fun `failed fetch leaves an error and does not mark notifications read`() = runBlocking {
        var acknowledged = false
        val model = NotificationsViewModel(
            FakeNotificationRepository(
                onFetch = { throw IllegalStateException("offline") },
                onMarkAllRead = { acknowledged = true },
            ),
        )
        model.refresh()
        assertFalse(model.state.value.loading)
        assertFalse(model.state.value.loaded)
        assertNotNull(model.state.value.error)
        assertFalse(acknowledged)
    }

    @Test fun `cancellation is propagated without becoming a user error`() = runBlocking {
        val model = NotificationsViewModel(
            FakeNotificationRepository(onFetch = { throw CancellationException("closed") }),
        )
        try { model.refresh(); fail("Cancellation must propagate") }
        catch (_: CancellationException) { }
        assertFalse(model.state.value.loading)
        assertNull(model.state.value.error)
    }
}
