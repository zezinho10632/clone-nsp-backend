package com.nsp.dashboard.migration

import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import tools.jackson.module.kotlin.jacksonObjectMapper
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import kotlin.test.*

@Testcontainers
class MonitoringHygieneResponsibleMigrationTest {
    companion object { @Container @JvmStatic val postgres = PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine")) }
    private val mapper = jacksonObjectMapper()
    private val target = UUID.fromString("c09f5361-81b9-474f-879f-ea3bb2a0936a")
    private val author = UUID.fromString("80d2819c-773d-482f-b77c-82a9336bda6c")
    private val sector = UUID.fromString("83996e55-4bfc-5b52-a63b-b89809afd8b3")
    private val second = UUID.fromString("1f33bc3b-6eab-5713-a83a-3596b3fa36a2")
    private val script = Files.readString(Path.of("src/main/resources/db/migration/V37__monitoring_hygiene_responsible_2026_11.sql"))
    private fun database(): JdbcTemplate {
        val name = "hygiene_" + UUID.randomUUID().toString().replace("-", "")
        JdbcTemplate(DriverManagerDataSource(postgres.jdbcUrl, postgres.username, postgres.password)).execute("CREATE DATABASE $name")
        val source = DriverManagerDataSource(postgres.jdbcUrl.replace("/${postgres.databaseName}", "/$name"), postgres.username, postgres.password)
        Flyway.configure().dataSource(source).target("36").load().migrate()
        return JdbcTemplate(source).also { jdbc ->
            for ((id, label) in listOf(target to "Monitor Fictício", author to "Responsável Fictício")) jdbc.update(
                "INSERT INTO users(id,name,email,password_hash,role,created_at,updated_at) VALUES (?,?,?,'ficticio','COLLABORATOR',now(),now())", id,label,"$id@example.test")
        }
    }
    private fun unit(jdbc: JdbcTemplate, id: UUID, name: String, competence: String = "2026-11"): UUID {
        jdbc.update("INSERT INTO sectors(id,name,created_at,updated_at) VALUES (?,?,now(),now()) ON CONFLICT DO NOTHING", id,name)
        val period = UUID.randomUUID()
        jdbc.update("INSERT INTO periods(id,sector_id,month,year,created_at,updated_at) VALUES (?,?,?,2026,now(),now())", period,id,competence.takeLast(2).toInt())
        jdbc.update("INSERT INTO monitoring_distributions(period_id,responsible_id,payload) VALUES (?,?,?::jsonb)", period,author,mapper.writeValueAsString(mapOf(
            "competence" to competence, "sectorId" to id, "responsible" to mapOf("id" to author), "approved" to mapOf("by" to author), "sent" to mapOf("by" to author))))
        return period
    }
    private fun entry(jdbc: JdbcTemplate, period: UUID, competence: String = "2026-11", unit: UUID = sector, kind: String = "hygiene", deleted: Boolean = false, by: UUID = author): UUID {
        val id = UUID.randomUUID()
        jdbc.update("INSERT INTO monitoring_entries(id,period_id,payload) VALUES (?,?,?::jsonb)", id,period,mapper.writeValueAsString(mapOf(
            "data" to mapOf("kind" to kind,"competence" to competence,"sectorId" to unit),"createdBy" to mapOf("id" to by,"name" to "Autor Fictício"),
            "updatedBy" to mapOf("id" to by,"name" to "Autor Fictício"),"deleted" to deleted)))
        return id
    }
    private fun payload(jdbc: JdbcTemplate, table: String, key: String, id: UUID) = jdbc.queryForObject("SELECT payload::text FROM $table WHERE $key = ?", String::class.java,id)!!
    @Test fun `dez transfere so autoria esperada preserva aprovacao outros meses setores metas e reaplicacao`() {
        val jdbc = database()
        val period = unit(jdbc,sector,"Unidade Fictícia A")
        val other = unit(jdbc,second,"Unidade Fictícia B")
        val third = unit(jdbc,UUID.randomUUID()," 2 c ")
        val october = unit(jdbc,sector,"Unidade Fictícia A","2026-10")
        val untouched = listOf(entry(jdbc,period,kind="patient"),entry(jdbc,period,deleted=true),entry(jdbc,other,unit=second),entry(jdbc,october,"2026-10"),entry(jdbc,period,by=target))
        val before = untouched.associateWith { payload(jdbc,"monitoring_entries","id",it) }
        val observations = (1..10).map { entry(jdbc,period) }
        jdbc.execute(script)
        for (id in observations) {
            val saved = mapper.readTree(payload(jdbc,"monitoring_entries","id",id))
            assertEquals(target.toString(),saved["createdBy"]["id"].asString())
            assertEquals("Monitor Fictício",saved["createdBy"]["name"].asString())
            assertEquals(target.toString(),saved["updatedBy"]["id"].asString())
        }
        for (id in listOf(period,other,third)) {
            val saved = mapper.readTree(payload(jdbc,"monitoring_distributions","period_id",id))
            assertEquals(target.toString(),saved["hygieneResponsible"]["id"].asString())
            assertEquals(author.toString(),saved["approved"]["by"].asString())
            assertEquals(author.toString(),saved["sent"]["by"].asString())
        }
        assertFalse(mapper.readTree(payload(jdbc,"monitoring_distributions","period_id",october)).has("hygieneResponsible"))
        for ((id,value) in before) assertEquals(value,payload(jdbc,"monitoring_entries","id",id))
        val auditCount = jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE details LIKE '%(V37)'",Int::class.java)
        assertEquals(4,auditCount)
        jdbc.execute(script)
        assertEquals(auditCount,jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE details LIKE '%(V37)'",Int::class.java))
    }
    @Test fun `nove nao transfere e ausencia de distribuicao ou setor nao impede demais atribuicoes`() {
        val jdbc = database(); val period = unit(jdbc,sector,"Unidade Fictícia A")
        val ids = (1..9).map { entry(jdbc,period) }
        val before = ids.associateWith { payload(jdbc,"monitoring_entries","id",it) }
        jdbc.execute(script)
        for ((id,value) in before) assertEquals(value,payload(jdbc,"monitoring_entries","id",id))
        assertEquals(target.toString(),mapper.readTree(payload(jdbc,"monitoring_distributions","period_id",period))["hygieneResponsible"]["id"].asString())
    }
    @Test fun `setor normalizado ambiguo pula so ele`() {
        val jdbc = database(); val period = unit(jdbc,sector,"Unidade Fictícia A")
        val a = unit(jdbc,UUID.randomUUID(),"2 C"); val b = unit(jdbc,UUID.randomUUID(),"2C")
        jdbc.execute(script)
        assertEquals(target.toString(),mapper.readTree(payload(jdbc,"monitoring_distributions","period_id",period))["hygieneResponsible"]["id"].asString())
        for (id in listOf(a,b)) assertFalse(mapper.readTree(payload(jdbc,"monitoring_distributions","period_id",id)).has("hygieneResponsible"))
    }
}
