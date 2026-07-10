package com.example.ptmanagercommon

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CleanArchitectureTest {
    private val appPkg = this::class.java.`package`!!.name
    private val roots = listOf(File("src/main/java"), File("build/generated/ptmCommon/main"))
    private val forbiddenDomain = listOf(
        "android.", "androidx.", "retrofit2.", "okhttp3.", "com.google.firebase.", "com.google.gson.",
    )
    private val forbiddenPresentation = listOf(
        "retrofit2.", "okhttp3.", "com.google.firebase.", "com.google.gson.",
    )

    @Test
    fun `android layers follow clean architecture boundaries`() {
        val violations = mutableListOf<String>()
        val seen = mutableListOf<String>()
        for (root in roots) {
            if (!root.exists()) continue
            val pkgRoot = root.resolve(appPkg.replace('.', '/'))
            if (!pkgRoot.exists()) continue
            for (file in pkgRoot.walkTopDown().filter { it.extension == "kt" }) {
                val rel = file.relativeTo(pkgRoot).invariantSeparatorsPath
                seen.add(rel)
                val pkg = rel.substringBeforeLast('/', "").replace('/', '.')
                val expected = listOf(appPkg, pkg).filter { it.isNotEmpty() }.joinToString(".")
                val lines = file.readLines()
                assertEquals("Package mismatch in $file", "package $expected", lines.first { it.startsWith("package ") })

                val layer = pkg.substringBefore('.')
                assertTrue("Unexpected layer '$layer' in $file", layer in setOf("", "domain", "data", "presentation"))

                lines.forEachIndexed { index, line ->
                    if (line.startsWith("package ")) return@forEachIndexed
                    val trimmed = line.trim()
                    if (trimmed.startsWith("//") || trimmed.startsWith("*")) return@forEachIndexed
                    val bad = when (layer) {
                        "domain" -> "$appPkg.data." in line || "$appPkg.presentation." in line ||
                            forbiddenDomain.any { line.startsWith("import $it") || " $it" in line }
                        "data" -> "$appPkg.presentation." in line
                        "presentation" -> "$appPkg.data." in line ||
                            forbiddenPresentation.any { line.startsWith("import $it") || " $it" in line }
                        else -> false
                    }
                    if (bad) violations.add("${file.path}:${index + 1}: $line")
                }
            }
        }
        assertTrue("No Kotlin sources scanned", seen.isNotEmpty())
        assertTrue(violations.joinToString("\n"), violations.isEmpty())
    }
}
