package com.ptmanager.backend.modules.payroll.application

import com.ptmanager.backend.common.BusinessError
import com.ptmanager.backend.common.BusinessException
import com.ptmanager.backend.modules.identity.api.*
import com.ptmanager.backend.modules.payroll.application.port.out.PlanPort
import com.ptmanager.backend.modules.payroll.domain.MonthlyPlan
import java.time.*
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class PlanInput(val revision: Long, val entries: Map<String, String>)
data class PlanView(val revision: Long, val entries: Map<String, String>, val availability: Map<Long, Map<String, String>>)

@Service
class PlanService(private val plans: PlanPort, private val accounts: Accounts, private val guard: WorkplaceAccessGuard) {
    @Transactional
    fun plan(store: Long, month: YearMonth, input: PlanInput? = null): PlanView {
        require(month.year in 1..9999)
        val id = guard.currentUserId()
        // Serialize first saves too, before a monthly row exists.
        val user = if (input == null) accounts.find(id) else accounts.lock(id)
        guard.requireMemberOf(store)
        val owner = user?.role == UserRole.EMPLOYER
        val staff = if (owner) accounts.members(store, UserRole.EMPLOYEE).mapNotNull { it.id } else emptyList()
        val rows = plans.findByWorkplaceIdAndPeriodKeyAndUserIdIn(store, month.toString(), staff + id)
        val own = rows.find { it.userId == id } ?: MonthlyPlan(store, id, month.toString())
        if (input != null) {
            if (input.revision != own.revision) throw BusinessException(BusinessError.STATE_CONFLICT, "서버 자료가 변경되었습니다. 다시 불러오세요.")
            require(input.entries.size <= if (owner) 2 + month.lengthOfMonth() * 49 else 31)
            val now = LocalDateTime.now(ZoneId.of("Asia/Seoul"))
            input.entries.forEach { (key, value) ->
                require(valid(month, owner, key, value, now)) { "계획 입력 형식 또는 날짜를 확인하세요." }
            }
            own.entries.clear()
            own.entries.putAll(input.entries)
            own.revision++
            plans.save(own)
        }
        return PlanView(own.revision, own.entries.toMap(), rows.filter { it.userId != id }.associate { it.userId to it.entries.toMap() })
    }

    private fun valid(month: YearMonth, owner: Boolean, key: String, value: String?, now: LocalDateTime): Boolean {
        if (key.length > 40 || value == null || value.length > 19) return false
        if (owner && (!value.matches(Regex("[0-9]{1,19}")) || value.toLongOrNull() == null)) return false
        if (owner && key in listOf("budget", "sales")) return true
        val parts = key.split('.')
        val day = runCatching { LocalDate.parse(parts.first()) }.getOrNull() ?: return false
        if (YearMonth.from(day) != month) return false
        if (!owner) {
            if (parts.size != 1 || !value.matches(Regex("[0-9]{1,2}-[0-9]{1,2}"))) return false
            val (start, end) = value.split('-').map { it.toInt() }
            return start < end && end <= 24
        }
        if (value.length > 12) return false
        if (parts.size == 2) return parts.last() == "sales"
        if (parts.size != 3) return false
        val hour = parts[1].toIntOrNull() ?: return false
        if (hour !in 0..23 || hour.toString() != parts[1]) return false
        return parts.last() == "forecast" || (parts.last() == "actual" && day.atTime(hour, 0).plusHours(1) <= now)
    }
}
