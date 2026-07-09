package com.ptmanager.backend.api

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import tools.jackson.databind.JsonNode
import tools.jackson.databind.node.ObjectNode
import tools.jackson.module.kotlin.jacksonObjectMapper
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * Exports or verifies the deterministic OpenAPI JSON contract at `docs/api/openapi.json`.
 * Run `./gradlew exportOpenApi` to regenerate the committed snapshot after API changes.
 */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiContractExportTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    private val mapper = jacksonObjectMapper()

    @Test
    fun openApiContractMatchesCommittedSnapshot() {
        val raw = mockMvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk)
            .andReturn()
            .response
            .getContentAsString(StandardCharsets.UTF_8)

        val root = mapper.readTree(raw) as ObjectNode
        // Normalize host-dependent servers entry so output is deterministic across machines.
        root.set("servers", mapper.createArrayNode().add(mapper.createObjectNode().put("url", "/")))

        val canonical = canonicalize(root)
        val formatted = mapper.writerWithDefaultPrettyPrinter().writeValueAsString(canonical) + "\n"

        val contractPath = Path.of("..", "docs", "api", "openapi.json").normalize()
        if (System.getProperty("ptm.openapi.update") == "true") {
            Files.createDirectories(contractPath.parent)
            Files.writeString(contractPath, formatted, StandardCharsets.UTF_8)
            return
        }

        assertTrue(
            Files.exists(contractPath),
            "Missing OpenAPI snapshot at $contractPath. Run `./gradlew exportOpenApi` in backend/.",
        )
        val committed = Files.readString(contractPath, StandardCharsets.UTF_8)
        assertEquals(
            committed,
            formatted,
            "docs/api/openapi.json is out of date with live /v3/api-docs. Run `./gradlew exportOpenApi` in backend/.",
        )
    }

    private fun canonicalize(node: JsonNode): JsonNode = when {
        node.isObject -> {
            val sorted = mapper.createObjectNode()
            for (name in node.propertyNames().sorted()) {
                sorted.set(name, canonicalize(node.get(name)))
            }
            sorted
        }
        node.isArray -> {
            val array = mapper.createArrayNode()
            for (item in node) {
                array.add(canonicalize(item))
            }
            array
        }
        else -> node
    }
}
