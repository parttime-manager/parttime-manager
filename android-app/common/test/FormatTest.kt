package com.example.ptmanagercommon

import com.example.ptmanagercommon.presentation.view.*

import com.example.ptmanagercommon.domain.model.*
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** 화면 여러 곳에서 함께 쓰는 Format 헬퍼들의 동작 고정. */
class FormatTest {
    @Test fun staffingUsesMinimumAndRoundsUp() {
        assertEquals(4L, recommendedStaff(2, 90001, 30000))
        assertEquals(2L, recommendedStaff(2, 100, 100))
        assertEquals(null, recommendedStaff(null, 100, 0))
    }

    @Test fun staffingHandlesMidnightAndSplitShifts() {
        val day = LocalDate.of(2026, 12, 31)
        val shift = ShiftDto(1, workDate = day.toString(), startTime = "23:00", endTime = "02:00")
        assertEquals(true, shift.covers(day.plusDays(1), 1))
        assertEquals(false, shift.covers(day.plusDays(1), 2))
        assertEquals(false, shift.copy(attendanceStatus = "ABSENT").covers(day, 23))
        assertEquals(2, longestRun(listOf(day, day, day.plusDays(1), day.plusDays(3))))
    }

    @Test
    fun laborPercentUsesCompletedWorkOnly() {
        val report = PayrollSummary(totalAmount = 4300000, actualAmount = 2850000)
        assertEquals(28.5, report.laborPercent(10000000)!!, 0.001)
        assertEquals(null, report.laborPercent(0))
        assertEquals(null, PayrollSummary().laborPercent(100))
    }

    @Test
    fun attachmentPreviewUsesPowerOfTwoSampling() {
        assertEquals(1, previewSampleSize(1024))
        assertEquals(2, previewSampleSize(1025))
        assertEquals(8, previewSampleSize(8000))
    }

    @Test
    fun shiftMinutes_counts_overnight_shift_across_midnight() {
        assertEquals(300, shiftMinutes("18:00:00", "23:00:00"))
        assertEquals(480, shiftMinutes("22:00:00", "06:00:00"))
        assertEquals(0, shiftMinutes(null, "06:00:00"))
        assertEquals(0, shiftMinutes("22:00", "이상한값"))
    }

    @Test
    fun weekBucketIndex_matches_backend_buckets() {
        val bucket = { day: Int -> weekBucketIndex(LocalDate.of(2026, 7, day)) }
        assertEquals(0, bucket(1))
        assertEquals(0, bucket(7))
        assertEquals(1, bucket(8))
        assertEquals(2, bucket(21))
        assertEquals(3, bucket(22))
        assertEquals(3, bucket(31))
    }

    @Test
    fun metaLine_drops_blank_parts() {
        assertEquals("김알바 · 2026-07-01", metaLine("김알바", "2026-07-01T10:00:00", "작성자"))
        assertEquals("작성자", metaLine(null, null, "작성자"))
        assertEquals("작성자 · 2026-07-01", metaLine(null, "2026-07-01T10:00:00", "작성자"))
    }
    @Test
    fun equal_times_mean_a_full_day_but_short_positive_intervals_truncate() {
        assertEquals(1440L, shiftMinutes("09:00:00", "09:00:00"))
        assertEquals(24.0, shiftHours("09:00:00", "09:00:00"), 0.0)
        assertEquals(8.0, shiftHours("22:00:00", "06:00:00"), 0.0)
        assertEquals(0.0, shiftHours(null, "06:00:00"), 0.0)
        assertEquals(0.0, shiftHours("09:00", "invalid"), 0.0)
        assertEquals(0L, shiftMinutes("09:00:00", "09:00:30"))
        assertEquals(0.0, shiftHours("09:00:00", "09:00:30"), 0.0)
    }
    @Test
    fun midnightConflictAndPayUseSharedCore() {
        val night = ShiftDto(1, workDate = "2026-12-31", startTime = "22:00", endTime = "06:00")
        val next = ShiftDto(2, workDate = "2027-01-01", startTime = "05:59", endTime = "06:00")
        assertEquals(true, night.conflictsWith(next))
        assertEquals(true, next.conflictsWith(night))
        assertEquals(false, night.conflictsWith(night))
        assertEquals(false, night.conflictsWith(next.copy(startTime = "06:00", endTime = "07:00")))
        assertEquals(false, night.conflictsWith(next.copy(startTime = null)))
        assertEquals(200L, next.copy(estimatedPay = 200).estimatedCost(10000))
        assertEquals(166L, next.estimatedCost(10000))
        assertEquals(80000L, night.estimatedCost(10000))
    }

    @Test
    fun commonDisplayFormattingKeepsNullsRemaindersAndRoleDefaults() {
        assertEquals("0시간", durationLabel(0))
        assertEquals("2시간", durationLabel(120))
        assertEquals("2시간 5분", durationLabel(125))
        assertEquals("2026-10-21 09:07", dateTimeLabel("2026-10-21T09:07:59+09:00"))
        assertEquals("", dateTimeLabel(null))
        assertEquals("알바", roleLabel(UserDto(1, role = "EMPLOYEE")))
        assertEquals("사장님", roleLabel(UserDto(1, role = "EMPLOYER")))
        assertEquals("user@example.test", roleLabel(UserDto(1, email = "user@example.test")))
    }

    @Test
    fun noticeDetailKeepsDifferentMissingAuthorAndEmptyTextRules() {
        val notice = NoticeDto(id = 1, createdAt = "2026-10-21T09:07:59Z")
        assertEquals("2026-10-21 09:07", noticeDetailMeta(notice, employer = false))
        assertEquals("사장님 · 2026-10-21 09:07", noticeDetailMeta(notice, employer = true))
        val blankAuthor = notice.copy(authorName = "")
        assertEquals(" · 2026-10-21 09:07", noticeDetailMeta(blankAuthor, employer = false))
        assertEquals("2026-10-21 09:07", noticeDetailMeta(blankAuthor, employer = true))
        assertEquals("", noticeDetailMeta(NoticeDto(id = 1), employer = false))
        assertEquals("사장님", noticeDetailMeta(NoticeDto(id = 1), employer = true))
    }
}
