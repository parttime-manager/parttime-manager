package com.ptmanager.backend.modules.payroll.domain

import jakarta.persistence.*

@Entity
@Table(name = "monthly_plan", uniqueConstraints = [UniqueConstraint(columnNames = ["workplace_id", "period_key", "user_id"])])
class MonthlyPlan(
    @Column(name = "workplace_id") val workplaceId: Long,
    @Column(name = "user_id") val userId: Long,
    @Column(name = "period_key", length = 7) val periodKey: String,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var revision: Long = 0,
    @ElementCollection
    @CollectionTable(name = "plan_entry", joinColumns = [JoinColumn(name = "plan_id")])
    @MapKeyColumn(name = "entry_key", length = 40)
    @Column(name = "entry_value", length = 19)
    val entries: MutableMap<String, String> = mutableMapOf(),
)
