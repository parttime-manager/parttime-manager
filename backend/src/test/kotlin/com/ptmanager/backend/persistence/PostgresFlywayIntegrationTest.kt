package com.ptmanager.backend.persistence

import com.ptmanager.backend.modules.identity.adapter.out.persistence.UserRepository
import com.ptmanager.backend.modules.identity.api.UserRole
import com.ptmanager.backend.modules.identity.domain.User
import com.ptmanager.backend.modules.shift.adapter.out.persistence.ShiftRepository
import com.ptmanager.backend.modules.shift.api.AttendanceStatus
import com.ptmanager.backend.modules.shift.domain.Shift
import com.ptmanager.backend.modules.workplace.adapter.out.persistence.WorkplaceRepository
import com.ptmanager.backend.modules.workplace.domain.Workplace
import com.ptmanager.backend.modules.identity.adapter.out.security.JwtTokenProvider
import com.jayway.jsonpath.JsonPath
import java.util.concurrent.Callable
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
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
 * Verifies production PostgreSQL 18.7 + Flyway (V1..V9) schema parity and JPA persistence.
 * Automatically skipped when Docker is unavailable locally; executes in CI with Docker.
 */
@EnabledIf("isDockerAvailable")
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@AutoConfigureMockMvc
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
    private lateinit var accounts: com.ptmanager.backend.modules.identity.api.Accounts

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
        assertTrue(applied.containsAll(listOf("1", "2", "3", "4", "5", "6", "7", "8", "9")), "Applied migrations: $applied")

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
        accounts.changeWage(workplace.id!!, employee.id!!, 13000)
        accounts.changeWage(workplace.id!!, employee.id!!, 14000)
        val rates = accounts.wages(workplace.id!!, listOf(employee.id!!)).getValue(employee.id!!)
        assertEquals(listOf(14000, 12000), rates.map { it.hourlyWage })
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

    @Test
    fun concurrentShiftCreationAndApprovalHaveOneWinner(@Autowired mvc: MockMvc, @Autowired tokens: JwtTokenProvider) {
        val wid = workplaceRepository.save(Workplace(name = "Cafe", address = "Seoul", inviteCode = "PG2000")).id!!
        fun person(name: String, role: UserRole = UserRole.EMPLOYEE) = userRepository.save(
            User(email = "$name@race.test", name = name, password = "encoded", role = role, workplaceId = wid),
        )
        val boss = person("boss", UserRole.EMPLOYER)
        val owner = person("owner")
        val applicant = person("applicant")
        fun send(user: User, path: String, body: String = "") = mvc.perform(
            post("/api/$path").header("Authorization", "Bearer ${tokens.createAccessToken(user.id!!, user.role.name)}")
                .contentType("application/json").content(body),
        ).andReturn().response
        fun race(action: () -> Int): List<Int> {
            val barrier = CyclicBarrier(2)
            return Executors.newFixedThreadPool(2).use { pool ->
                pool.invokeAll(List(2) { Callable { barrier.await(); action() } }).map { it.get() }.sorted()
            }
        }
        val date = "2030-05-01"
        val body = """{"workplaceId":$wid,"employeeId":${owner.id},"workDate":"$date","startTime":"09:00","endTime":"14:00"}"""
        assertEquals(listOf(201, 409), race { send(boss, "shifts", body).status })
        val shift = shiftRepository.findByEmployeeIdOrderByWorkDateAscStartTimeAsc(owner.id!!).single()
        assertEquals(200, send(boss, "shifts/publish?workplaceId=$wid&from=$date&to=$date").status)
        val swap = send(owner, "swap-requests", """{"shiftId":${shift.id},"reason":"request"}""")
        val id = JsonPath.read<Int>(swap.contentAsString, "$.id")
        assertEquals(201, send(applicant, "swap-requests/$id/applications").status)
        assertEquals(listOf(200, 409), race {
            send(boss, "swap-requests/$id/approve", """{"applicantId":${applicant.id}}""").status
        })
        assertEquals(applicant.id, shiftRepository.findById(shift.id!!).orElseThrow().employeeId)
    }

    @Test
    fun attendanceBurstAndRestore(@Autowired mvc: MockMvc, @Autowired tokens: JwtTokenProvider,
                                   @Autowired qr: com.ptmanager.backend.modules.workplace.application.QrCodeService) {
        val wid = workplaceRepository.save(Workplace(name = "복구 테스트", address = "Seoul", inviteCode = "PG3000")).id!!
        fun person(name: String, role: UserRole) = userRepository.save(
            User(email = "$name@restore.test", name = name, password = "encoded", role = role, workplaceId = wid, hourlyWage = 12000))
        fun auth(user: User) = "Bearer " + tokens.createAccessToken(user.id!!, user.role.name)
        val boss = auth(person("boss", UserRole.EMPLOYER))
        val day = LocalDate.now(java.time.ZoneId.of("Asia/Seoul"))
        val month = java.time.YearMonth.from(day)
        val shifts = (1..8).map {
            val worker = person("staff$it", UserRole.EMPLOYEE)
            val shift = shiftRepository.save(Shift(workplaceId = wid, employeeId = worker.id!!, workDate = day,
                startTime = LocalTime.NOON, endTime = LocalTime.of(13, 0), published = true))
            shift.id!! to auth(worker)
        }
        val query = "?workplaceId=$wid&yearMonth=$month"
        fun save() = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/payroll/plan$query")
            .header("Authorization", boss).contentType("application/json")
            .content("""{"revision":0,"entries":{"sales":"210000"}}""")).andReturn().response.status
        val token = qr.issue(wid)
        fun checkIn(row: Pair<Long, String>) = mvc.perform(post("/api/shifts/${row.first}/check-in")
            .header("Authorization", row.second).contentType("application/json")
            .content("""{"qrToken":"$token"}""")).andReturn().response.status
        Executors.newFixedThreadPool(8).use { pool ->
            assertEquals(listOf(200, 409), pool.invokeAll(List(2) { Callable { save() } }).map { it.get() }.sorted())
            val start = System.nanoTime()
            val results = pool.invokeAll(shifts.map { row -> Callable { checkIn(row) } }).map { it.get() }
            println("8 check-ins (ms): ${(System.nanoTime() - start) / 1000000}")
            assertEquals(List(8) { 200 }, results)
            assertEquals(409, checkIn(shifts.first()))
        }
        val start = System.nanoTime()
        val response = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/payroll$query")
            .header("Authorization", boss)).andReturn().response
        println("Monthly payroll (ms): ${(System.nanoTime() - start) / 1000000}")
        assertEquals(200, response.status)
        assertEquals(96000, JsonPath.read<Int>(response.contentAsString, "$.totalAmount"))

        fun execute(vararg args: String): String {
            val result = postgres.execInContainer(*args)
            assertEquals(0, result.exitCode, result.stderr)
            return result.stdout.trim()
        }
        execute("pg_dump", "-U", "ptmanager", "-Fc", "-f", "/tmp/drill.dump", "ptmanager")
        execute("createdb", "-U", "ptmanager", "drill")
        execute("pg_restore", "--exit-on-error", "-U", "ptmanager", "-d", "drill", "/tmp/drill.dump")
        fun restored(sql: String) = execute("psql", "-U", "ptmanager", "-d", "drill", "-Atc", sql)
        assertEquals("8", restored("SELECT count(*) FROM shift WHERE workplace_id=$wid AND checked_in_at IS NOT NULL"))
        assertEquals("210000", restored("SELECT entry_value FROM plan_entry e JOIN monthly_plan p ON e.plan_id=p.id WHERE p.workplace_id=$wid AND entry_key='sales'"))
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
