package com.ptmanager.backend

import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CleanArchitectureTest {
    private val source = File("src/main/kotlin/com/ptmanager/backend")
    private val dependencies = linkedMapOf(
        "notification" to emptySet(),
        "identity" to setOf("notification"),
        "workplace" to setOf("identity", "notification"),
        "shift" to setOf("identity", "workplace", "notification"),
        "swap" to setOf("identity", "shift", "notification"),
        "payroll" to setOf("identity", "workplace", "shift"),
        "notice" to setOf("identity", "notification"),
        "handover" to setOf("identity"),
    )

    @Test
    fun `module dependencies are acyclic and every module is registered`() {
        val modules = source.resolve("modules").listFiles()!!.filter { it.isDirectory }.map { it.name }.toSet()
        assertEquals(dependencies.keys, modules)
        val earlier = mutableSetOf<String>()
        dependencies.forEach { (module, allowed) ->
            assertTrue(earlier.containsAll(allowed), "$module must depend only on earlier modules")
            earlier.add(module)
        }
    }

    @Test
    fun `modules expose only api and dependencies point inward`() {
        val violations = mutableListOf<String>()
        for (file in source.walkTopDown().filter { it.extension == "kt" }) {
            val path = file.relativeTo(source).invariantSeparatorsPath
            val pkg = path.substringBeforeLast('/', "").replace('/', '.')
            val expected = listOf("com.ptmanager.backend", pkg).filter { it.isNotEmpty() }.joinToString(".")
            val lines = file.readLines()
            assertEquals("package $expected", lines.first { it.startsWith("package ") }, path)
            val module = pkg.removePrefix("modules.").substringBefore('.')
            val layer = pkg.removePrefix("modules.$module.")
            if (pkg.startsWith("modules.")) {
                assertTrue(module in dependencies, path)
                assertTrue(layer.substringBefore('.') in setOf("api", "domain", "application", "adapter"), path)
            } else {
                assertTrue(pkg.substringBefore('.') in setOf("common", "configuration", ""), path)
            }
            lines.forEachIndexed { index, line ->
                if (line.startsWith("package ")) return@forEachIndexed
                val badReference = references.findAll(line).any { match ->
                    val (target, targetLayer) = match.destructured
                    when {
                        path == "configuration/DataSeeder.kt" -> false // @Profile("!prod") fixture
                        module !in dependencies -> true
                        target != module -> target !in dependencies.getValue(module) ||
                            targetLayer != "api" || layer == "domain" || layer == "api"
                        layer == "api" -> targetLayer != "api"
                        layer == "domain" -> targetLayer !in setOf("api", "domain")
                        layer.startsWith("application") -> targetLayer == "adapter"
                        layer.startsWith("adapter.inbound") -> ".adapter.out." in line
                        layer.startsWith("adapter.out.") && targetLayer == "adapter" ->
                            ".adapter.inbound." in line || (".adapter.out." in line && !line.contains(".$layer."))
                        else -> false
                    }
                }
                val inward = layer.startsWith("application") || layer == "domain" || layer == "api"
                val badLayer = when {
                    pkg.startsWith("modules.") && "com.ptmanager.backend.configuration." in line -> true
                    layer.startsWith("adapter.inbound") && "@Transactional" in line -> true
                    layer == "api" && ("org.springframework." in line || "jakarta.persistence." in line) -> true
                    layer.startsWith("application") &&
                        ("jakarta.persistence." in line || "org.springframework.data.jpa." in line) -> true
                    inward -> listOf("io.opentelemetry.", "io.micrometer.")
                        .any { it in line }
                    else -> false
                }
                if (badReference || badLayer) violations.add("$path:${index + 1}: $line")
            }
        }
        assertTrue(violations.isEmpty(), violations.joinToString("\n"))
    }

    // Inspect fully qualified uses as well as imports, including aliased imports.
    private val references = Regex("""com\.ptmanager\.backend\.modules\.(\w+)\.(\w+)""")
}
