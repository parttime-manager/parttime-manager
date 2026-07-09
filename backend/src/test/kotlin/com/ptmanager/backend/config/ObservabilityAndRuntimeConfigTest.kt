package com.ptmanager.backend.config

import com.jayway.jsonpath.JsonPath
import com.ptmanager.backend.configuration.OtelOptInEnvironmentPostProcessor
import com.ptmanager.backend.configuration.TraceparentResponseFilter
import io.micrometer.tracing.Tracer
import io.opentelemetry.sdk.trace.export.SpanExporter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.SpringApplication
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.core.env.Environment
import org.springframework.core.env.MapPropertySource
import org.springframework.core.env.StandardEnvironment
import org.springframework.core.task.AsyncTaskExecutor
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.util.concurrent.TimeUnit

@SpringBootTest
@AutoConfigureMockMvc
class ObservabilityAndRuntimeConfigTest {

    @Autowired
    private lateinit var environment: Environment

    @Autowired
    private lateinit var applicationTaskExecutor: AsyncTaskExecutor

    @Autowired
    private lateinit var tracerProvider: ObjectProvider<Tracer>

    @Autowired
    private lateinit var spanExporters: ObjectProvider<SpanExporter>

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Test
    fun virtualThreadsAreEnabledForRuntimeAndTaskExecution() {
        assertEquals("true", environment.getProperty("spring.threads.virtual.enabled"))
        val ranOnVirtualThread = applicationTaskExecutor.submit<Boolean> {
            Thread.currentThread().isVirtual
        }.get(5, TimeUnit.SECONDS)
        assertTrue(ranOnVirtualThread, "Expected applicationTaskExecutor to execute on a Java 21 virtual thread")
    }

    @Test
    fun otlpExportIsDisabledByDefaultWithoutEndpointWhileTracerStaysActive() {
        assertEquals("false", environment.getProperty("management.tracing.export.otlp.enabled"))
        assertEquals("false", environment.getProperty("management.logging.export.otlp.enabled"))
        assertEquals("false", environment.getProperty("management.otlp.metrics.export.enabled"))
        assertTrue(
            spanExporters.orderedStream().toList().isEmpty(),
            "No OTLP SpanExporter must be created when OTEL_EXPORTER_OTLP_ENDPOINT is unset",
        )
        assertNotNull(tracerProvider.ifAvailable, "Micrometer OTel Tracer should be available for context propagation")
    }

    @Test
    fun otelOptInProcessorEnablesOtlpOnlyWhenEndpointIsConfigured() {
        val processor = OtelOptInEnvironmentPostProcessor()
        val app = SpringApplication()

        val unsetEnv = StandardEnvironment()
        processor.postProcessEnvironment(unsetEnv, app)
        assertEquals(false, unsetEnv.getProperty("management.tracing.export.otlp.enabled", Boolean::class.java))
        assertEquals(false, unsetEnv.getProperty("management.logging.export.otlp.enabled", Boolean::class.java))
        assertEquals(false, unsetEnv.getProperty("management.otlp.metrics.export.enabled", Boolean::class.java))

        val optInEnv = StandardEnvironment().apply {
            propertySources.addFirst(
                MapPropertySource(
                    "testOtel",
                    mapOf(OtelOptInEnvironmentPostProcessor.ENV_ENDPOINT to "http://collector.internal:4318/"),
                ),
            )
        }
        processor.postProcessEnvironment(optInEnv, app)
        assertEquals(true, optInEnv.getProperty("management.tracing.export.otlp.enabled", Boolean::class.java))
        assertEquals(
            "http://collector.internal:4318/v1/traces",
            optInEnv.getProperty("management.opentelemetry.tracing.export.otlp.endpoint"),
        )

        assertEquals(false, optInEnv.getProperty("management.otlp.metrics.export.enabled", Boolean::class.java))
        val explicitPathEnv = StandardEnvironment().apply {
            propertySources.addFirst(
                MapPropertySource(
                    "testOtelExplicit",
                    mapOf(
                        OtelOptInEnvironmentPostProcessor.ENV_ENDPOINT to "http://collector.internal:4318/v1/traces",
                        "OTEL_METRICS_EXPORT_ENABLED" to "true",
                    ),
                ),
            )
        }
        processor.postProcessEnvironment(explicitPathEnv, app)
        assertEquals("true", explicitPathEnv.getProperty("management.otlp.metrics.export.enabled"))
        assertEquals("http://collector.internal:4318/v1/metrics", explicitPathEnv.getProperty("management.otlp.metrics.export.url"))
        assertEquals(
            "http://collector.internal:4318/v1/traces",
            explicitPathEnv.getProperty("management.opentelemetry.tracing.export.otlp.endpoint"),
        )
    }

    @Test
    fun w3cTraceparentIsPropagatedWithoutLeakingJwtTokens() {
        val incomingTraceId = "4bf92f3577b34da6a3ce929d0e0e4736"
        val incomingSpanId = "00f067aa0ba902b7"
        val incomingTraceparent = "00-$incomingTraceId-$incomingSpanId-01"

        val loginBody = mockMvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"email":"employee@ptmanager.test","password":"password"}"""),
        ).andExpect(status().isOk).andReturn().response.contentAsString
        val accessToken: String = JsonPath.read(loginBody, "$.accessToken")

        val response = mockMvc.perform(
            get("/api/auth/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
                .header(TraceparentResponseFilter.TRACEPARENT_HEADER, incomingTraceparent),
        )
            .andExpect(status().isOk)
            .andReturn()
            .response

        val responseTraceparent = response.getHeader(TraceparentResponseFilter.TRACEPARENT_HEADER)
        assertNotNull(responseTraceparent, "Response should include W3C traceparent header")
        val parts = responseTraceparent!!.split("-")
        assertEquals(4, parts.size)
        assertEquals("00", parts[0])
        assertEquals(incomingTraceId, parts[1], "Incoming W3C traceId must be preserved")
        assertEquals(16, parts[2].length)
        assertNotEquals(incomingSpanId, parts[2], "Server span should generate a new child spanId")
        assertEquals("01", parts[3])

        val allResponseHeaderValues = response.headerNames.flatMap { name -> response.getHeaders(name) }
        assertFalse(
            allResponseHeaderValues.any { it.contains(accessToken) || it.contains("Bearer ") },
            "JWT or Authorization header must never be leaked in response headers",
        )
    }
}
