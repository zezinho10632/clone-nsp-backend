package com.nsp.dashboard

import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertTrue

class ArchitectureTest {
    @Test fun `dominio e casos de uso respeitam fronteiras e nao existem contratos DTO`() {
        val violations = mutableListOf<String>()
        Files.walk(Path.of("src/main/kotlin")).use { paths -> paths.filter { it.toString().endsWith(".kt") }.forEach { file ->
            val source = Files.readString(file)
            val packageName = Regex("(?m)^package (.+)$").find(source)!!.groupValues[1]
            Regex("(?m)^import (.+)$").findAll(source).forEach { match ->
                val imported = match.groupValues[1]
                if (".domain" in packageName && (listOf(".adapter.",".usecase.",".config.").any { it in imported } || imported.startsWith("org.springframework.web.") || imported.startsWith("org.springframework.http.")))
                    violations.add("$file: domain importa $imported")
                if (".usecase" in packageName && ".adapter.rest" in imported) violations.add("$file: usecase importa $imported")
            }
            Regex("\\b(?:class|interface|object|typealias)\\s+(\\w*DTO)\\b").findAll(source).forEach { violations.add("$file: contrato ${it.groupValues[1]}") }
            if (file.fileName.toString().endsWith("DTO.kt")) violations.add("$file: arquivo DTO")
        } }
        assertTrue(violations.isEmpty(),violations.joinToString("\n"))
    }
}
