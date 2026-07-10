package com.ptmanager.backend.modules.payroll.application.port.out

import com.ptmanager.backend.modules.payroll.domain.MonthlyPlan

interface PlanPort {
    fun findByWorkplaceIdAndPeriodKeyAndUserIdIn(
        workplaceId: Long,
        periodKey: String,
        ids: Collection<Long>,
    ): List<MonthlyPlan>
    fun save(entity: MonthlyPlan): MonthlyPlan
}
