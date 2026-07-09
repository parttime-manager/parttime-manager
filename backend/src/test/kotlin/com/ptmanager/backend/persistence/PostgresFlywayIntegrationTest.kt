package com.ptmanager.backend.persistence

import com.ptmanager.backend.modules.identity.adapter.out.persistence.UserRepository
import com.ptmanager.backend.modules.identity.api.UserRole
import com.ptmanager.backend.modules.identity.domain.User
import com.ptmanager.backend.modules.shift.adapter.out.persistence.ShiftRepository
import com.ptmanager.backend.modules.shift.api.AttendanceStatus
import com.ptmanager.backend.modules.shift.domain.Shift
import com.ptmanager.backend.modules.workplace.adapter.out.persistence.WorkplaceRepository
import com.ptmanager.backend.modules.workplace.domain.Workplace
import java.time.LocalDate
import java.time.LocalTime
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIf
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.test.context.TestPropertySource
import org.testcontainers.DockerClientFactory
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer

/**
 * Verifies production PostgreSQL 18.7 + Flyway (V1..V5) schema parity and JPA persistence.
 * Automatically skipped when Docker is unavailable locally; executes in CI with Docker.
 */
@EnabledIf("isDockerAvailable")
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@TestPropertySource(
    properties = [
        "spring.flyway.enabled=true",
        "spring.flyway.locations=classpath:db/migration",
        "spring.flyway.baseline-on-migrate=false",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.h2.console.enabled=false",
    ],
)
class PostgresFlywayIntegrationTest {

    @Autowired
    private lateinit var flyway: Flyway

    @Autowired
    private lateinit var workplaceRepository: WorkplaceRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var shiftRepository: ShiftRepository

    @Test
    fun flywayMigrationsApplyCleanlyAndRepositoriesPersistOnPostgres() {
        val applied = flyway.info().applied().map { it.version.version }
        assertTrue(applied.containsAll(listOf("1", "2", "3", "4", "5")), "Applied migrations: $applied")

        val workplace = workplaceRepository.save(
            Workplace(name = "PG Parity Cafe", address = "Seoul", inviteCode = "PG1870"),
        )
        val employee = userRepository.save(
            User(
                email = "pg-emp@ptmanager.test",
                password = "encoded-password",
                name = "Postgres Tester",
                role = UserRole.EMPLOYEE,
                workplaceId = workplace.id,
                hourlyWage = 12000,
            ),
        )
        val shift = shiftRepository.save(
            Shift(
                workplaceId = workplace.id!!,
                employeeId = employee.id!!,
                workDate = LocalDate.of(2026, 12, 21),
                startTime = LocalTime.of(9, 0),
                endTime = LocalTime.of(14, 0),
                attendanceStatus = AttendanceStatus.SCHEDULED,
                published = true,
            ),
        )

        val loaded = shiftRepository.findById(shift.id!!).orElseThrow()
        assertEquals(workplace.id, loaded.workplaceId)
        assertEquals(employee.id, loaded.employeeId)
        assertTrue(loaded.published)
    }

    companion object {
        @JvmStatic
        fun isDockerAvailable(): Boolean = runCatching {
            DockerClientFactory.instance().isDockerAvailable
        }.getOrDefault(false)

        @Container
        @ServiceConnection
        @JvmStatic
        val postgres: PostgreSQLContainer = PostgreSQLContainer("postgres:18.7")
            .withDatabaseName("ptmanager")
            .withUsername("ptmanager")
            .withPassword("ptmanager")
    }
}
