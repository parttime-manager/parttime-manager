package com.example.ptmanagercommon.data.repository

import com.example.ptmanagercommon.data.ApiService
import com.example.ptmanagercommon.data.Network
import com.example.ptmanagercommon.data.Push
import com.example.ptmanagercommon.data.TokenStore
import com.example.ptmanagercommon.data.toUserMessage as mapErrorToUserMessage
import com.example.ptmanagercommon.domain.model.ApproveSwapRequest
import com.example.ptmanagercommon.domain.model.CheckInRequest
import com.example.ptmanagercommon.domain.model.CorrectionRequest
import com.example.ptmanagercommon.domain.model.CreateHandoverRequest
import com.example.ptmanagercommon.domain.model.CreateJoinRequest
import com.example.ptmanagercommon.domain.model.CreateNoticeRequest
import com.example.ptmanagercommon.domain.model.CreateShiftRequest
import com.example.ptmanagercommon.domain.model.CreateSwapRequest
import com.example.ptmanagercommon.domain.model.CreateWorkplaceRequest
import com.example.ptmanagercommon.domain.model.DecisionRequest
import com.example.ptmanagercommon.domain.model.LoginRequest
import com.example.ptmanagercommon.domain.model.NoticeAttachmentDto
import com.example.ptmanagercommon.domain.model.NotificationSettingUpdate
import com.example.ptmanagercommon.domain.model.PlanInput
import com.example.ptmanagercommon.domain.model.RegisterDeviceTokenRequest
import com.example.ptmanagercommon.domain.model.SignupRequest
import com.example.ptmanagercommon.domain.model.UpdateProfileRequest
import com.example.ptmanagercommon.domain.model.UpdateShiftRequest
import com.example.ptmanagercommon.domain.model.UpdateWageRequest
import com.example.ptmanagercommon.domain.repository.AppDependencies
import com.example.ptmanagercommon.domain.repository.AuthRepository
import com.example.ptmanagercommon.domain.repository.ErrorMapper
import com.example.ptmanagercommon.domain.repository.HandoverRepository
import com.example.ptmanagercommon.domain.repository.NoticeRepository
import com.example.ptmanagercommon.domain.repository.NotificationRepository
import com.example.ptmanagercommon.domain.repository.PayrollRepository
import com.example.ptmanagercommon.domain.repository.PushGateway
import com.example.ptmanagercommon.domain.repository.SessionStore
import com.example.ptmanagercommon.domain.repository.ShiftRepository
import com.example.ptmanagercommon.domain.repository.SwapRepository
import com.example.ptmanagercommon.domain.repository.WorkplaceRepository
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException

class RemotePtManagerRepository(
    private val api: ApiService,
    private val previewClient: OkHttpClient = OkHttpClient.Builder().followRedirects(false).build(),
) : AuthRepository,
    WorkplaceRepository,
    ShiftRepository,
    SwapRepository,
    NoticeRepository,
    HandoverRepository,
    NotificationRepository,
    PayrollRepository {

    override suspend fun signup(body: SignupRequest) = api.signup(body)
    override suspend fun login(body: LoginRequest) = api.login(body)
    override suspend fun logout() = api.logout()
    override suspend fun me() = api.me()
    override suspend fun updateProfile(body: UpdateProfileRequest) = api.updateProfile(body)

    override suspend fun getWorkplace(id: Long) = api.getWorkplace(id)
    override suspend fun createWorkplace(body: CreateWorkplaceRequest) = api.createWorkplace(body)
    override suspend fun getMembers(id: Long, role: String?) = api.getMembers(id, role)
    override suspend fun createJoinRequest(body: CreateJoinRequest) = api.createJoinRequest(body)
    override suspend fun getJoinRequests(workplaceId: Long, status: String?) = api.getJoinRequests(workplaceId, status)
    override suspend fun decideJoinRequest(id: Long, body: DecisionRequest) = api.decideJoinRequest(id, body)
    override suspend fun getQrToken(id: Long) = api.getQrToken(id)
    override suspend fun updateMemberWage(wid: Long, uid: Long, body: UpdateWageRequest) =
        api.updateMemberWage(wid, uid, body)
    override suspend fun removeMember(wid: Long, uid: Long) = api.removeMember(wid, uid)

    override suspend fun getShifts(
        workplaceId: Long?,
        employeeId: String?,
        from: String?,
        to: String?,
        status: String?,
    ) = api.getShifts(workplaceId, employeeId, from, to, status)
    override suspend fun getShift(id: Long) = api.getShift(id)
    override suspend fun createShift(body: CreateShiftRequest) = api.createShift(body)
    override suspend fun publishShifts(workplaceId: Long, from: String, to: String) =
        api.publishShifts(workplaceId, from, to)
    override suspend fun updateShift(id: Long, body: UpdateShiftRequest) = api.updateShift(id, body)
    override suspend fun deleteShift(id: Long) = api.deleteShift(id)
    override suspend fun checkIn(id: Long, body: CheckInRequest) = api.checkIn(id, body)
    override suspend fun checkOut(id: Long, body: CheckInRequest) = api.checkOut(id, body)
    override suspend fun corrections(id: Long) = api.corrections(id)
    override suspend fun requestCorrection(id: Long, request: CorrectionRequest) = api.requestCorrection(id, request)
    override suspend fun decideCorrection(id: Long, correctionId: Long, approve: Boolean) =
        api.decideCorrection(id, correctionId, approve)

    override suspend fun createSwapRequest(body: CreateSwapRequest) = api.createSwapRequest(body)
    override suspend fun getSwapRequests(workplaceId: Long, view: String, status: String?) =
        api.getSwapRequests(workplaceId, view, status)
    override suspend fun getSwapRequest(id: Long) = api.getSwapRequest(id)
    override suspend fun applyToSwap(id: Long) = api.applyToSwap(id)
    override suspend fun getMySwapApplications(status: String?) = api.getMySwapApplications(status)
    override suspend fun getSwapApplications(id: Long) = api.getSwapApplications(id)
    override suspend fun approveSwap(id: Long, body: ApproveSwapRequest) = api.approveSwap(id, body)
    override suspend fun rejectSwap(id: Long) = api.rejectSwap(id)

    override suspend fun getNotices(workplaceId: Long, page: Int, size: Int) = api.getNotices(workplaceId, page, size)
    override suspend fun getNotice(id: Long) = api.getNotice(id)
    override suspend fun getNoticeUnread(workplaceId: Long) = api.getNoticeUnread(workplaceId)
    override suspend fun markNoticesRead() = api.markNoticesRead()
    override suspend fun createNotice(body: CreateNoticeRequest) = api.createNotice(body)
    override suspend fun deleteNotice(id: Long) = api.deleteNotice(id)
    override suspend fun uploadAttachment(name: String, mimeType: String?, bytes: ByteArray): NoticeAttachmentDto {
        val part = MultipartBody.Part.createFormData("file", name, bytes.toRequestBody(mimeType?.toMediaTypeOrNull()))
        return api.uploadAttachment(part)
    }
    override suspend fun fetchPreviewBytes(url: String): ByteArray? = runCatching {
        val request = Request.Builder().url(url).build()
        previewClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            response.body?.bytes()
        }
    }.getOrNull()

    override suspend fun getHandovers(workplaceId: Long, category: String?) = api.getHandovers(workplaceId, category)
    override suspend fun createHandover(body: CreateHandoverRequest) = api.createHandover(body)
    override suspend fun deleteHandover(id: Long) = api.deleteHandover(id)

    override suspend fun getNotifications(isRead: Boolean?, page: Int, size: Int) =
        api.getNotifications(isRead, page, size)
    override suspend fun getNotificationUnreadCount() = api.getNotificationUnreadCount()
    override suspend fun markAllNotificationsRead() = api.markAllNotificationsRead()
    override suspend fun getNotificationSetting() = api.getNotificationSetting()
    override suspend fun updateNotificationSetting(body: NotificationSettingUpdate) =
        api.updateNotificationSetting(body)
    override suspend fun registerDeviceToken(body: RegisterDeviceTokenRequest) = api.registerDeviceToken(body)
    override suspend fun deleteDeviceToken(token: String) = api.deleteDeviceToken(token)

    override suspend fun getMyPayroll(yearMonth: String) = api.getMyPayroll(yearMonth)
    override suspend fun getPayroll(workplaceId: Long, yearMonth: String) = api.getPayroll(workplaceId, yearMonth)
    override suspend fun getWeeklyPayroll(workplaceId: Long, yearMonth: String) =
        api.getWeeklyPayroll(workplaceId, yearMonth)
    override suspend fun plan(store: Long, month: String) = api.plan(store, month)
    override suspend fun savePlan(store: Long, month: String, input: PlanInput) = api.savePlan(store, month, input)
}

object DataErrorMapper : ErrorMapper {
    override fun toUserMessage(error: Throwable): String = error.mapErrorToUserMessage()
    override fun isConflict(error: Throwable): Boolean = (error as? HttpException)?.code() == 409
}

class DataDependencies(
    private val repository: RemotePtManagerRepository = RemotePtManagerRepository(Network.api),
    override val session: SessionStore = TokenStore,
    override val push: PushGateway = Push,
    override val errors: ErrorMapper = DataErrorMapper,
) : AppDependencies {
    override val auth: AuthRepository get() = repository
    override val workplaces: WorkplaceRepository get() = repository
    override val shifts: ShiftRepository get() = repository
    override val swaps: SwapRepository get() = repository
    override val notices: NoticeRepository get() = repository
    override val handovers: HandoverRepository get() = repository
    override val notifications: NotificationRepository get() = repository
    override val payroll: PayrollRepository get() = repository
}
