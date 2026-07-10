package com.example.ptmanagercommon.domain.repository

import com.example.ptmanagercommon.domain.model.ApproveSwapRequest
import com.example.ptmanagercommon.domain.model.CheckInRequest
import com.example.ptmanagercommon.domain.model.CorrectionDto
import com.example.ptmanagercommon.domain.model.CorrectionRequest
import com.example.ptmanagercommon.domain.model.CreateHandoverRequest
import com.example.ptmanagercommon.domain.model.CreateJoinRequest
import com.example.ptmanagercommon.domain.model.CreateNoticeRequest
import com.example.ptmanagercommon.domain.model.CreateShiftRequest
import com.example.ptmanagercommon.domain.model.CreateSwapRequest
import com.example.ptmanagercommon.domain.model.CreateWorkplaceRequest
import com.example.ptmanagercommon.domain.model.DecisionRequest
import com.example.ptmanagercommon.domain.model.HandoverDto
import com.example.ptmanagercommon.domain.model.JoinRequestDto
import com.example.ptmanagercommon.domain.model.LoginRequest
import com.example.ptmanagercommon.domain.model.MyPayrollSummary
import com.example.ptmanagercommon.domain.model.NoticeAttachmentDto
import com.example.ptmanagercommon.domain.model.NoticeDto
import com.example.ptmanagercommon.domain.model.NotificationDto
import com.example.ptmanagercommon.domain.model.NotificationSettingDto
import com.example.ptmanagercommon.domain.model.NotificationSettingUpdate
import com.example.ptmanagercommon.domain.model.PageResponse
import com.example.ptmanagercommon.domain.model.PayrollSummary
import com.example.ptmanagercommon.domain.model.PlanInput
import com.example.ptmanagercommon.domain.model.PlanView
import com.example.ptmanagercommon.domain.model.PublishResult
import com.example.ptmanagercommon.domain.model.QrTokenResponse
import com.example.ptmanagercommon.domain.model.RegisterDeviceTokenRequest
import com.example.ptmanagercommon.domain.model.ShiftDto
import com.example.ptmanagercommon.domain.model.SignupRequest
import com.example.ptmanagercommon.domain.model.SwapApplicationDto
import com.example.ptmanagercommon.domain.model.SwapRequestDetailDto
import com.example.ptmanagercommon.domain.model.SwapRequestDto
import com.example.ptmanagercommon.domain.model.TokenResponse
import com.example.ptmanagercommon.domain.model.UnreadCount
import com.example.ptmanagercommon.domain.model.UnreadFlag
import com.example.ptmanagercommon.domain.model.UpdateProfileRequest
import com.example.ptmanagercommon.domain.model.UpdateShiftRequest
import com.example.ptmanagercommon.domain.model.UpdateWageRequest
import com.example.ptmanagercommon.domain.model.UserDto
import com.example.ptmanagercommon.domain.model.WeeklyPayrollSummary
import com.example.ptmanagercommon.domain.model.WorkplaceDto

interface AuthRepository {
    suspend fun signup(body: SignupRequest): TokenResponse
    suspend fun login(body: LoginRequest): TokenResponse
    suspend fun logout()
    suspend fun me(): UserDto
    suspend fun updateProfile(body: UpdateProfileRequest): UserDto
}

interface WorkplaceRepository {
    suspend fun getWorkplace(id: Long): WorkplaceDto
    suspend fun createWorkplace(body: CreateWorkplaceRequest): WorkplaceDto
    suspend fun getMembers(id: Long, role: String? = null): List<UserDto>
    suspend fun createJoinRequest(body: CreateJoinRequest): JoinRequestDto
    suspend fun getJoinRequests(workplaceId: Long, status: String? = null): List<JoinRequestDto>
    suspend fun decideJoinRequest(id: Long, body: DecisionRequest): JoinRequestDto
    suspend fun getQrToken(id: Long): QrTokenResponse
    suspend fun updateMemberWage(wid: Long, uid: Long, body: UpdateWageRequest): UserDto
    suspend fun removeMember(wid: Long, uid: Long)
}

interface ShiftRepository {
    suspend fun getShifts(
        workplaceId: Long? = null,
        employeeId: String? = null,
        from: String? = null,
        to: String? = null,
        status: String? = null,
    ): List<ShiftDto>
    suspend fun getShift(id: Long): ShiftDto
    suspend fun createShift(body: CreateShiftRequest): ShiftDto
    suspend fun publishShifts(workplaceId: Long, from: String, to: String): PublishResult
    suspend fun updateShift(id: Long, body: UpdateShiftRequest): ShiftDto
    suspend fun deleteShift(id: Long)
    suspend fun checkIn(id: Long, body: CheckInRequest): ShiftDto
    suspend fun checkOut(id: Long, body: CheckInRequest): ShiftDto
    suspend fun corrections(id: Long): List<CorrectionDto>
    suspend fun requestCorrection(id: Long, request: CorrectionRequest): CorrectionDto
    suspend fun decideCorrection(id: Long, correctionId: Long, approve: Boolean): CorrectionDto
}

interface SwapRepository {
    suspend fun createSwapRequest(body: CreateSwapRequest): SwapRequestDto
    suspend fun getSwapRequests(workplaceId: Long, view: String, status: String? = null): List<SwapRequestDto>
    suspend fun getSwapRequest(id: Long): SwapRequestDetailDto
    suspend fun applyToSwap(id: Long): SwapApplicationDto
    suspend fun getMySwapApplications(status: String? = null): List<SwapApplicationDto>
    suspend fun getSwapApplications(id: Long): List<SwapApplicationDto>
    suspend fun approveSwap(id: Long, body: ApproveSwapRequest): SwapRequestDto
    suspend fun rejectSwap(id: Long): SwapRequestDto
}

interface NoticeRepository {
    suspend fun getNotices(workplaceId: Long, page: Int = 0, size: Int = 20): PageResponse<NoticeDto>
    suspend fun getNotice(id: Long): NoticeDto
    suspend fun getNoticeUnread(workplaceId: Long): UnreadFlag
    suspend fun markNoticesRead()
    suspend fun createNotice(body: CreateNoticeRequest): NoticeDto
    suspend fun deleteNotice(id: Long)
    suspend fun uploadAttachment(name: String, mimeType: String?, bytes: ByteArray): NoticeAttachmentDto
    suspend fun fetchPreviewBytes(url: String): ByteArray?
}

interface HandoverRepository {
    suspend fun getHandovers(workplaceId: Long, category: String? = null): List<HandoverDto>
    suspend fun createHandover(body: CreateHandoverRequest): HandoverDto
    suspend fun deleteHandover(id: Long)
}

interface NotificationRepository {
    suspend fun getNotifications(
        isRead: Boolean? = null,
        page: Int = 0,
        size: Int = 20,
    ): PageResponse<NotificationDto>
    suspend fun getNotificationUnreadCount(): UnreadCount
    suspend fun markAllNotificationsRead()
    suspend fun getNotificationSetting(): NotificationSettingDto
    suspend fun updateNotificationSetting(body: NotificationSettingUpdate): NotificationSettingDto
    suspend fun registerDeviceToken(body: RegisterDeviceTokenRequest)
    suspend fun deleteDeviceToken(token: String)
}

interface PayrollRepository {
    suspend fun getMyPayroll(yearMonth: String): MyPayrollSummary
    suspend fun getPayroll(workplaceId: Long, yearMonth: String): PayrollSummary
    suspend fun getWeeklyPayroll(workplaceId: Long, yearMonth: String): WeeklyPayrollSummary
    suspend fun plan(store: Long, month: String): PlanView
    suspend fun savePlan(store: Long, month: String, input: PlanInput): PlanView
}

interface SessionStore {
    val userId: Long
    val role: String?
    val workplaceId: Long
    val name: String?
    val email: String?
    val isLoggedIn: Boolean
    fun saveSession(token: TokenResponse)
    fun updateUser(user: UserDto)
    fun setWorkplaceId(id: Long)
    fun clear()
}

interface PushGateway {
    fun registerCurrentToken()
    suspend fun currentToken(): String?
    fun invalidateLocalToken()
}

interface ErrorMapper {
    fun toUserMessage(error: Throwable): String
    fun isConflict(error: Throwable): Boolean
}

interface AppDependencies {
    val auth: AuthRepository
    val workplaces: WorkplaceRepository
    val shifts: ShiftRepository
    val swaps: SwapRepository
    val notices: NoticeRepository
    val handovers: HandoverRepository
    val notifications: NotificationRepository
    val payroll: PayrollRepository
    val session: SessionStore
    val push: PushGateway
    val errors: ErrorMapper
}

object AppDeps {
    @Volatile
    private var current: AppDependencies? = null

    private val defaultErrors = object : ErrorMapper {
        override fun toUserMessage(error: Throwable): String = error.message ?: "알 수 없는 오류가 발생했습니다."
        override fun isConflict(error: Throwable): Boolean = false
    }

    fun init(deps: AppDependencies) {
        current = deps
    }

    private fun required(): AppDependencies =
        checkNotNull(current) { "AppDeps.init() must be called before accessing dependencies." }

    val auth: AuthRepository get() = required().auth
    val workplaces: WorkplaceRepository get() = required().workplaces
    val shifts: ShiftRepository get() = required().shifts
    val swaps: SwapRepository get() = required().swaps
    val notices: NoticeRepository get() = required().notices
    val handovers: HandoverRepository get() = required().handovers
    val notifications: NotificationRepository get() = required().notifications
    val payroll: PayrollRepository get() = required().payroll
    val session: SessionStore get() = required().session
    val push: PushGateway get() = required().push
    val errors: ErrorMapper get() = current?.errors ?: defaultErrors
}
