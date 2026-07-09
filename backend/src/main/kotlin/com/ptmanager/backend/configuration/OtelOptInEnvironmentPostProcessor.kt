package com.ptmanager.backend.configuration

import org.springframework.boot.EnvironmentPostProcessor
import org.springframework.boot.SpringApplication
import org.springframework.core.env.ConfigurableEnvironment
import org.springframework.core.env.MapPropertySource

/**
 * Enables OTLP trace export strictly as opt-in when `OTEL_EXPORTER_OTLP_ENDPOINT` is configured.
 * When unset (default local dev and test runs), OTLP export stays disabled so no background exporter
 * attempts to connect to `localhost:4318`, while in-process W3C trace context propagation stays active.
 */
class OtelOptInEnvironmentPostProcessor : EnvironmentPostProcessor {

    override fun postProcessEnvironment(environment: ConfigurableEnvironment, application: SpringApplication) {
        val rawEndpoint = environment.getProperty(ENV_ENDPOINT)?.trim().orEmpty()
        if (rawEndpoint.isEmpty()) {
            environment.propertySources.addFirst(
                MapPropertySource(
                    PROPERTY_SOURCE_NAME,
                    mapOf(
                        "management.tracing.export.otlp.enabled" to false,
                        "management.logging.export.otlp.enabled" to false,
                        "management.otlp.metrics.export.enabled" to false,
                    ),
                ),
            )
            return
        }

        val normalizedBase = rawEndpoint.trimEnd('/')
        val tracesEndpoint = if (normalizedBase.endsWith("/v1/traces")) {
            normalizedBase
        } else {
            "$normalizedBase/v1/traces"
        }
        environment.propertySources.addFirst(
            MapPropertySource(
                PROPERTY_SOURCE_NAME,
                mapOf(
                    "management.tracing.export.otlp.enabled" to true,
                    "management.opentelemetry.tracing.export.otlp.endpoint" to tracesEndpoint,
                    "management.logging.export.otlp.enabled" to false,
                    "management.otlp.metrics.export.enabled" to environment.getProperty("OTEL_METRICS_EXPORT_ENABLED").toBoolean(),
                    "management.otlp.metrics.export.url" to tracesEndpoint.removeSuffix("/v1/traces") + "/v1/metrics",
                ),
            ),
        )
    }

    companion object {
        const val ENV_ENDPOINT = "OTEL_EXPORTER_OTLP_ENDPOINT"
        private const val PROPERTY_SOURCE_NAME = "ptmanagerOtelOptIn"
    }
}
