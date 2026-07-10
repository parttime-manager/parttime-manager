package com.ptmanager.backend.payroll

import com.ptmanager.backend.common.BusinessError
import com.ptmanager.backend.common.BusinessException
import com.ptmanager.backend.modules.identity.api.Accounts
import com.ptmanager.backend.modules.identity.api.UserResponse
import com.ptmanager.backend.modules.identity.api.UserRole
import com.ptmanager.backend.modules.identity.api.WorkplaceAccessGuard
import com.ptmanager.backend.modules.payroll.application.LaborCostService
import com.ptmanager.backend.modules.shift.api.AttendanceStatus
import com.ptmanager.backend.modules.shift.api.ShiftResponse
import com.ptmanager.backend.modules.shift.api.Shifts
import com.ptmanager.backend.modules.workplace.api.Workplaces
import java.time.Instant
import java.time.LocalTime
import java.time.YearMonth
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito.*

class LaborCostServiceTest {
    private val workplaces = mock(Workplaces::class.java)
    private val shifts = mock(Shifts::class.java)
    private val users = mock(Accounts::class.java)
    private val access = mock(WorkplaceAccessGuard::class.java)
    private val service = LaborCostService(workplaces, shifts, users, access)

    private fun employee(id: Long, name: String = "", workplaceId: Long? = null, hourlyWage: Int = 0) =
        UserResponse(id, "", name, UserRole.EMPLOYEE, workplaceId, hourlyWage, null, null, null)

    private val month = YearMonth.of(2026, 3)

    private fun givenShifts(vararg records: ShiftResponse) {
        `when`(workplaces.exists(1L)).thenReturn(true)
        `when`(shifts.forPayroll(1L, month.atDay(1), month.atEndOfMonth()))
            .thenReturn(records.toList())
        val employees = listOf(employee(id = 2L, name = "직원", hourlyWage = 10000), employee(id = 3L, name = "미편성", hourlyWage = 12000))
        `when`(users.members(1L, UserRole.EMPLOYEE)).thenReturn(employees)
        `when`(users.profiles(anyIterable<Long>())).thenAnswer { invocation ->
            val ids = invocation.getArgument<Iterable<Long>>(0).toSet()
            employees.filter { it.id in ids }
        }
    }

    private fun shift(day: Int, start: String = "09:00", end: String = "09:01") = ShiftResponse(
        id = null, employeeName = null, createdAt = null, updatedAt = null, published = true,
        attendanceStatus = AttendanceStatus.SCHEDULED, checkedInAt = null, checkedOutAt = null,
        workplaceId = 1L, employeeId = 2L, workDate = month.atDay(day),
        startTime = LocalTime.parse(start), endTime = LocalTime.parse(end),
    )

    @Test
    fun monthlyReportPreservesEmployeeOrderZeroRowsAndPerShiftRounding() {
        givenShifts(shift(1), shift(2), shift(3).copy(employeeId = 99L))

        val report = service.calculate(1L, month.atDay(1), month.atEndOfMonth())

        assertEquals(listOf(2L, 99L, 3L), report.employees.map { it.employeeId })
        assertEquals(listOf(2L, 1L, 0L), report.employees.map { it.totalMinutes })
        assertEquals(listOf(332L, 0L, 0L), report.employees.map { it.cost })
        assertEquals("(unknown)", report.employees[1].name)
        assertEquals(332L, report.totalCost)
    }

    @Test
    fun weeklyReportPreservesBoundariesPerShiftRoundingAndEmployeeFilter() {
        givenShifts(*listOf(1, 7, 8, 14, 15, 21, 22, 28, 29, 31).map { shift(it) }.toTypedArray())

        val weeks = service.weeklyTotals(1L, month)

        assertEquals(listOf(1, 2, 3, 4), weeks.map { it.week })
        assertEquals(listOf(332L, 332L, 332L, 664L), weeks.map { it.amount })
        assertEquals(listOf(0L, 0L, 0L, 0L), service.weeklyTotals(1L, month, 3L).map { it.amount })
    }

    @Test
    fun reportsUseValidAttendanceOtherwiseScheduledMinutesAndExcludeAbsences() {
        val checkIn = Instant.parse("2026-03-01T09:00:00Z")
        givenShifts(
            shift(1).copy(checkedInAt = checkIn, checkedOutAt = checkIn.plusSeconds(90 * 60)),
            shift(2, "22:00", "06:00"),
            shift(3, "09:00", "09:00"),
            shift(4, "09:00", "10:00").copy(checkedInAt = checkIn),
            shift(5, "09:00", "10:00").copy(checkedInAt = checkIn, checkedOutAt = checkIn),
            shift(6, "09:00", "10:00").copy(checkedInAt = checkIn, checkedOutAt = checkIn.minusSeconds(60)),
            shift(7).copy(attendanceStatus = AttendanceStatus.ABSENT),
        )

        val report = service.calculate(1L, month.atDay(1), month.atEndOfMonth())

        assertEquals(2190L, report.employees.first().totalMinutes)
        assertEquals(365000L, report.totalCost)
        assertEquals(15000L, report.actualCost)
        assertEquals(90L, report.daily.single().minutes)
        assertEquals(15000L, report.daily.single().amount)
        assertEquals(listOf(365000L, 0L, 0L, 0L), service.weeklyTotals(1L, month).map { it.amount })
    }

    @Test
    fun myPayrollIncludesOnlyTheCurrentEmployee() {
        givenShifts(shift(1, "09:00", "10:00"), shift(8).copy(employeeId = 3L))
        `when`(users.find(2L)).thenReturn(employee(id = 2L, workplaceId = 1L, hourlyWage = 10000))

        val report = service.myPayroll(2L, month)

        assertEquals("2026-03", report.yearMonth)
        assertEquals(10000, report.hourlyWage)
        assertEquals(60L, report.workedMinutes)
        assertEquals(10000L, report.amount)
        assertEquals(listOf(10000L, 0L, 0L, 0L), report.weeks.map { it.amount })
        verify(shifts, times(1)).forPayroll(1L, month.atDay(1), month.atEndOfMonth())
        verify(users, never()).profiles(anyIterable<Long>())
    }

    @Test
    fun myPayrollRoundsEachShiftOnce() {
        givenShifts(shift(1), shift(2))
        `when`(users.find(2L)).thenReturn(employee(id = 2L, workplaceId = 1L, hourlyWage = 10000))

        val report = service.myPayroll(2L, month)

        assertEquals(332L, report.amount)
        assertEquals(listOf(332L, 0L, 0L, 0L), report.weeks.map { it.amount })
    }

    @Test
    fun reportsUseTheRateOnEachShiftDate() {
        givenShifts(shift(1, end = "10:00"), shift(8, end = "10:00"))
        `when`(users.find(2L)).thenReturn(employee(id = 2L, workplaceId = 1L, hourlyWage = 12000))
        val rates = listOf(8 to 12000, 1 to 10000).map { (day, rate) ->
            com.ptmanager.backend.modules.identity.api.WageRate(month.atDay(day), rate)
        }
        `when`(users.wages(1L, listOf(2L))).thenReturn(mapOf(2L to rates))
        `when`(users.wages(1L, setOf(2L, 3L))).thenReturn(mapOf(2L to rates))
        val report = service.myPayroll(2L, month)
        assertEquals(22000L, report.amount)
        assertEquals(report.amount, report.weeks.sumOf { it.amount })
        assertEquals(report.amount, service.calculate(1L, month.atDay(1), month.atEndOfMonth()).totalCost)
    }

    @Test
    fun myPayrollWithoutShiftsUsesCurrentWageAndZeroTotals() {
        givenShifts()
        `when`(users.find(3L)).thenReturn(employee(id = 3L, workplaceId = 1L, hourlyWage = 12000))

        val report = service.myPayroll(3L, month)

        assertEquals(12000, report.hourlyWage)
        assertEquals(0L, report.workedMinutes)
        assertEquals(0L, report.amount)
        assertEquals(listOf(0L, 0L, 0L, 0L), report.weeks.map { it.amount })
    }

    @Test
    fun myPayrollRejectsMissingUserOrWorkplaceBeforeQueryingShifts() {
        `when`(users.find(2L)).thenReturn(null)
        assertThrows<NoSuchElementException> { service.myPayroll(2L, month) }
        `when`(users.find(2L)).thenReturn(employee(id = 2L))
        assertThrows<IllegalArgumentException> { service.myPayroll(2L, month) }
        verifyNoInteractions(workplaces, shifts)
    }

    @Test
    fun bothReportsCheckMembershipBeforeQueryingWorkplaceOrShifts() {
        doThrow(BusinessException(BusinessError.ACCESS_DENIED, "접근 거부")).`when`(access).requireMemberOf(1L)

        assertThrows<BusinessException> { service.calculate(1L, month.atDay(1), month.atEndOfMonth()) }
        assertThrows<BusinessException> { service.weeklyTotals(1L, month) }
        verifyNoInteractions(workplaces, shifts, users)
    }

    @Test
    fun missingWorkplaceAndReversedRangeFailBeforeQueryingShifts() {
        assertThrows<NoSuchElementException> { service.calculate(1L, month.atDay(1), month.atEndOfMonth()) }
        assertThrows<NoSuchElementException> { service.weeklyTotals(1L, month) }
        `when`(workplaces.exists(1L)).thenReturn(true)
        assertThrows<IllegalArgumentException> { service.calculate(1L, month.atEndOfMonth(), month.atDay(1)) }
        verifyNoInteractions(shifts, users)
    }
}
