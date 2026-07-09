package com.ptmanager.backend.configuration

import io.micrometer.tracing.Tracer
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.Ordered
import org.springframework.web.filter.OncePerRequestFilter

/**
 * Propagates W3C `traceparent` on HTTP responses without exposing JWTs or authorization metadata.
 */
@Configuration
class ObservabilityConfig {

    @Bean
    fun traceparentResponseFilter(tracerProvider: ObjectProvider<Tracer>): FilterRegistrationBean<TraceparentResponseFilter> =
        FilterRegistrationBean(TraceparentResponseFilter(tracerProvider)).apply {
            // Run after Spring Boot's ServerHttpObservationFilter (HIGHEST_PRECEDENCE + 1) so the active span exists.
            order = Ordered.HIGHEST_PRECEDENCE + 10
        }
}

class TraceparentResponseFilter(
    private val tracerProvider: ObjectProvider<Tracer>,
) : OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val context = tracerProvider.ifAvailable?.currentSpan()?.context()
        if (context != null) {
            val traceId = context.traceId()
            val spanId = context.spanId()
            if (traceId.length == 32 && spanId.length == 16) {
                val flags = if (context.sampled() == true) "01" else "00"
                response.setHeader(TRACEPARENT_HEADER, "00-$traceId-$spanId-$flags")
            }
        }
        filterChain.doFilter(request, response)
    }

    companion object {
        const val TRACEPARENT_HEADER = "traceparent"
    }
}
