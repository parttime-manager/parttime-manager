package com.ptmanager.backend.modules.notification.api

interface Notifications {
    fun notify(userId: Long, type: NotificationType, message: String, targetType: String? = null, targetId: Long? = null)
    fun notifyAll(userIds: List<Long>, type: NotificationType, message: String, targetType: String? = null, targetId: Long? = null)
}
