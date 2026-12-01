package com.nsp.dashboard.migration

import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.util.UUID
import kotlin.test.*

/** V38 sobre a V37 com dados fictícios: só estrutura e uma permissão do ADMIN; nada existente muda. */
@Testcontainers
class AssistantSupportRequestsMigrationTest {
    companion object {
        @Container @JvmStatic val postgres = PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
    }

    private fun database(name: String): Pair<DriverManagerDataSource, JdbcTemplate> {
        JdbcTemplate(DriverManagerDataSource(postgres.jdbcUrl, postgres.username, postgres.password)).execute("CREATE DATABASE $name")
        val source = DriverManagerDataSource(postgres.jdbcUrl.replace("/${postgres.databaseName}", "/$name"), postgres.username, postgres.password)
        Flyway.configure().dataSource(source).target("37").load().migrate()
        return source to JdbcTemplate(source)
    }

    @Test fun `V38 cria a tabela vazia, da a permissao so ao ADMIN e nao muda o que existe`() {
        val (source, jdbc) = database("v38_estrutura")
        val permissionsBefore = jdbc.queryForObject("SELECT count(*) FROM permissions", Int::class.java)!!
        val grantsBefore = jdbc.queryForObject("SELECT count(*) FROM role_permissions", Int::class.java)!!
        Flyway.configure().dataSource(source).target("38").load().migrate()
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM assistant_support_requests", Int::class.java))
        assertEquals(permissionsBefore + 1, jdbc.queryForObject("SELECT count(*) FROM permissions", Int::class.java))
        assertEquals(grantsBefore + 1, jdbc.queryForObject("SELECT count(*) FROM role_permissions", Int::class.java))
        assertEquals(listOf("ADMIN"), jdbc.queryForList("""SELECT rp.role FROM role_permissions rp JOIN permissions p ON p.id = rp.permission_id
            WHERE p.name = 'ASSISTANT_REQUEST_MANAGE'""", String::class.java))
    }

    @Test fun `situacao so aceita aberto ou resolvido e resolvido exige quando foi resolvido`() {
        val (source, jdbc) = database("v38_regras")
        Flyway.configure().dataSource(source).load().migrate()
        fun insert(status: String, resolvedAt: String?) = jdbc.update("""INSERT INTO assistant_support_requests(id, requested_by, requested_by_name, requested_at, message, status, resolved_at)
            VALUES (?, ?, 'Pessoa Fictícia', now(), 'Pedido fictício', ?, ?::timestamptz)""", UUID.randomUUID(), UUID.randomUUID(), status, resolvedAt)
        assertEquals(1, insert("OPEN", null))
        assertEquals(1, insert("RESOLVED", "2026-12-01T10:00:00Z"))
        assertFailsWith<DataIntegrityViolationException> { insert("PENDENTE", null) }
        assertFailsWith<DataIntegrityViolationException> { insert("RESOLVED", null) }
        assertFailsWith<DataIntegrityViolationException> { insert("OPEN", "2026-12-01T10:00:00Z") }
    }
}
