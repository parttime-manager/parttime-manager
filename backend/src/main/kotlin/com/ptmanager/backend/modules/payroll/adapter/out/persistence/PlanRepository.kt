package com.ptmanager.backend.modules.payroll.adapter.out.persistence

import com.ptmanager.backend.modules.payroll.application.port.out.PlanPort
import com.ptmanager.backend.modules.payroll.domain.MonthlyPlan
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Component

interface PlanRepository : JpaRepository<MonthlyPlan, Long> {
    @EntityGraph(attributePaths = ["entries"])
    fun findByWorkplaceIdAndPeriodKeyAndUserIdIn(workplaceId: Long, periodKey: String, ids: Collection<Long>): List<MonthlyPlan>
}

@Component
class PlanPersistenceAdapter(private val repo: PlanRepository) : PlanPort {
    override fun findByWorkplaceIdAndPeriodKeyAndUserIdIn(
        workplaceId: Long,
        periodKey: String,
        ids: Collection<Long>,
    ) = repo.findByWorkplaceIdAndPeriodKeyAndUserIdIn(workplaceId, periodKey, ids)
    override fun save(entity: MonthlyPlan) = repo.save(entity)
}
