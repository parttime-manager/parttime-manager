package com.ptmanager.backend.modules.shift.domain

import jakarta.persistence.*
import java.time.Instant

@Entity
@Table(name = "attendance_correction")
class AttendanceCorrection(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,
    val shiftId: Long,
    val employeeId: Long,
    val previousIn: Instant?,
    val previousOut: Instant?,
    val requestedIn: Instant,
    val requestedOut: Instant,
    @Column(length = 300) val reason: String,
    val requestedAt: Instant = Instant.now(),
    var approved: Boolean? = null,
    var decidedBy: Long? = null,
    var decidedAt: Instant? = null,
)
