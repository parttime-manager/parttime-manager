package com.ptmanager.backend.modules.payroll.application

import com.ptmanager.backend.modules.identity.api.Accounts
import com.ptmanager.backend.modules.identity.api.wageOn
import com.ptmanager.backend.modules.identity.api.UserRole
import com.ptmanager.backend.modules.identity.api.WorkplaceAccessGuard
import com.ptmanager.backend.modules.payroll.application.LaborCostReport.EmployeeCost
import com.ptmanager.backend.modules.payroll.application.WeeklyPayrollSummary.WeeklyCost
import com.ptmanager.backend.modules.shift.api.AttendanceStatus
import com.ptmanager.backend.modules.shift.api.ShiftResponse
import com.ptmanager.backend.modules.shift.api.Shifts
import com.ptmanager.backend.modules.workplace.api.Workplaces
import com.ptmanager.core.WorkCore
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth
import java.util.NoSuchElementException
import org.springframework.stereotype.Service

@Service
class LaborCostService(
    private val workplaces: Workplaces,
    private val shifts: Shifts,
    private val accounts: Accounts,
    private val accessGuard: WorkplaceAccessGuard,
) {

    fun myPayroll(userId: Long, month: YearMonth): MyPayrollSummary {
        val user = accounts.find(userId) ?: throw NoSuchElementException("사용자를 찾을 수 없습니다.")
        val workplaceId = user.workplaceId
            ?: throw IllegalArgumentException("소속 매장이 없습니다.")
        val shifts = payableShifts(workplaceId, month.atDay(1), month.atEndOfMonth())
            .filter { it.published && it.employeeId == userId }
        val weeks = weeklyCosts(workplaceId, shifts, mapOf(userId to user.hourlyWage))
        return MyPayrollSummary(
            yearMonth = month.toString(),
            hourlyWage = user.hourlyWage,
            workedMinutes = shifts.sumOf { actualOrScheduledMinutes(it) },
            amount = weeks.sumOf { it.amount },
            weeks = weeks,
        )
    }

    fun calculate(workplaceId: Long, from: LocalDate, to: LocalDate): LaborCostReport {
        val records = payableShifts(workplaceId, from, to).groupBy { it.employeeId }
        val ids = records.keys + accounts.members(workplaceId, UserRole.EMPLOYEE).map { it.id!! }
        val users = accounts.profiles(ids).associateBy { it.id }
        val rates = accounts.wages(workplaceId, ids)
        val daily = sortedMapOf<LocalDate, DailyLabor>()
        val employees = ids.map { id ->
            val user = users[id]
            val wage = user?.hourlyWage ?: 0
            val shifts = records[id].orEmpty()
            val cost = shifts.sumOf { shift ->
                val pay = WorkCore.pay(actualOrScheduledMinutes(shift), rates[id].wageOn(shift.workDate, wage))
                if (shift.checkedInAt != null && shift.checkedOutAt?.isAfter(shift.checkedInAt) == true) {
                    val date = shift.workDate
                    val prior = daily[date] ?: DailyLabor(date, 0, 0)
                    daily[date] = DailyLabor(date, prior.minutes + actualOrScheduledMinutes(shift), prior.amount + pay)
                }
                pay
            }
            EmployeeCost(id, user?.name ?: "(unknown)", shifts.sumOf { actualOrScheduledMinutes(it) }, wage, cost)
        }

        return LaborCostReport(workplaceId, from, to, employees.sumOf { it.cost }, employees,
            daily.values.sumOf { it.amount }, daily.values.toList())
    }

    /**
     * 월을 4주 버킷(1–7, 8–14, 15–21, 22–말일)으로 나눠 주차별 인건비 합계를 낸다.
     * 근무는 한 번만 조회해 일자로 버킷에 분배한다. (calculate를 4번 부르지 않음)
     */
    fun weeklyTotals(workplaceId: Long, month: YearMonth, employeeId: Long? = null): List<WeeklyCost> {
        val shifts = payableShifts(workplaceId, month.atDay(1), month.atEndOfMonth())
            .filter { employeeId == null || it.employeeId == employeeId }
        val wages = accounts.profiles(shifts.map { it.employeeId }.distinct())
            .associate { it.id to it.hourlyWage }

        return weeklyCosts(workplaceId, shifts, wages)
    }

    private fun weeklyCosts(workplaceId: Long, shifts: List<ShiftResponse>, wages: Map<Long?, Int>): List<WeeklyCost> {
        val rates = accounts.wages(workplaceId, shifts.map { it.employeeId }.distinct())
        val buckets = LongArray(WEEK_BUCKETS)
        for (shift in shifts) {
            val index = WorkCore.weekBucket(shift.workDate)
            val wage = rates[shift.employeeId].wageOn(shift.workDate, wages[shift.employeeId] ?: 0)
            buckets[index] += WorkCore.pay(actualOrScheduledMinutes(shift), wage)
        }
        return buckets.mapIndexed { i, amount -> WeeklyCost(week = i + 1, amount = amount) }
    }

    private fun payableShifts(workplaceId: Long, from: LocalDate, to: LocalDate): List<ShiftResponse> {
        accessGuard.requireMemberOf(workplaceId)
        if (!workplaces.exists(workplaceId)) {
            throw NoSuchElementException("Workplace not found.")
        }
        require(!to.isBefore(from)) { "'to' must not be before 'from'." }
        return shifts.forPayroll(workplaceId, from, to)
            .filter { it.attendanceStatus != AttendanceStatus.ABSENT }
    }

    /** 출퇴근 기록이 모두 있으면 실제 근무시간, 없으면 편성 시간으로 계산한다. */
    private fun actualOrScheduledMinutes(shift: ShiftResponse): Long {
        val inAt = shift.checkedInAt
        val outAt = shift.checkedOutAt
        val actual = if (inAt != null && outAt != null) Duration.between(inAt, outAt) else null
        return WorkCore.minutes(shift.startTime, shift.endTime, actual)
    }

    companion object {
        private const val WEEK_BUCKETS = 4
    }
}
