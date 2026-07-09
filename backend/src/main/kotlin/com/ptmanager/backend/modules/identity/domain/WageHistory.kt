package com.ptmanager.backend.modules.identity.domain

import jakarta.persistence.*
import java.time.LocalDate

@Entity
@Table(name = "wage_history", uniqueConstraints = [
    UniqueConstraint(columnNames = ["workplace_id", "employee_id", "effective_from"]),
])
class WageHistory(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null,
    @Column(name = "workplace_id") val workplaceId: Long,
    @Column(name = "employee_id") val employeeId: Long,
    @Column(name = "effective_from") val effectiveFrom: LocalDate,
    var hourlyWage: Int,
)
