package com.example.ptmanagercommon

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ptmanager.core.WorkCore
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkCoreDeviceTest {
    @Test
    fun pureKotlinWorkCoreComputesScheduleAndPayrollOnDevice() {
        val date = LocalDate.of(2026, 12, 31)
        val start = LocalTime.of(22, 0)
        val end = LocalTime.of(6, 0)
        val nextDay = date.plusDays(1)
        assertEquals(nextDay.atTime(end), WorkCore.scheduledEnd(date, start, end))
        assertTrue(WorkCore.conflicts(date, start, end, nextDay, LocalTime.MIDNIGHT, end))
        assertEquals(80000L, WorkCore.pay(WorkCore.minutes(start, end), 10000))
        assertEquals(3, WorkCore.weekBucket(date))
    }
}
