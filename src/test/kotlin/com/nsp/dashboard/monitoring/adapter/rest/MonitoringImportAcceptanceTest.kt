package com.nsp.dashboard.monitoring.adapter.rest

import com.nsp.dashboard.TestcontainersConfiguration
import com.nsp.dashboard.identity.domain.*
import com.nsp.dashboard.identity.usecase.port.*
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request
import tools.jackson.databind.ObjectMapper
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlin.test.*

/** Planilha fictícia no formato do tablet: uma aba por meta, linhas reservadas e tabela de resumo à direita. */
@SpringBootTest(properties = ["nsp.ai.provider=none"])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class MonitoringImportAcceptanceTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper
    @Autowired lateinit var users: UserRepositoryPort
    @Autowired lateinit var passwords: PasswordHasherPort
    @Autowired lateinit var jdbc: JdbcTemplate
    private lateinit var admin: String
    private lateinit var collaborator: String
    private lateinit var collaboratorId: UUID
    private lateinit var sector: UUID

    @BeforeEach fun setup() {
        jdbc.update("DELETE FROM monitoring_import_batches"); jdbc.update("DELETE FROM monitoring_column_aliases"); jdbc.update("DELETE FROM monitoring_sector_aliases"); jdbc.update("DELETE FROM periods"); jdbc.update("DELETE FROM sectors")
        fun account(role: Role): Pair<UUID, String> {
            val user = users.save(User.create("Pessoa Fictícia $role", "${UUID.randomUUID()}@exemplo.test", passwords.hash("senha-ficticia-123"), role, null, Instant.now()))
            val login = call("POST", "/auth/login", null, mapOf("email" to user.email, "password" to "senha-ficticia-123"))
            return user.id to (data(login)["token"] as String)
        }
        admin = account(Role.ADMIN).second
        account(Role.COLLABORATOR).also { collaboratorId = it.first; collaborator = it.second }
        sector = UUID.fromString(data(call("POST", "/sectors", admin, mapOf("name" to "Unidade Fictícia Alfa")))["id"].toString())
    }

    private fun workbook(): ByteArray = XSSFWorkbook().use { book ->
        val date = book.createCellStyle().apply { dataFormat = book.creationHelper.createDataFormat().getFormat("dd/mm/yyyy") }
        fun sheet(name: String, vararg rows: List<Any?>) = book.createSheet(name).also { sheet ->
            rows.forEachIndexed { r, values -> val row = sheet.createRow(r); values.forEachIndexed { c, v -> when (v) {
                null -> Unit
                is LocalDate -> row.createCell(c).apply { setCellValue(v); cellStyle = date }
                is Number -> row.createCell(c).setCellValue(v.toDouble())
                else -> row.createCell(c).setCellValue(v.toString())
            } } }
        }
        sheet("META 01",
            listOf("DATA DE ADMISSÃO NA UNIDADE", "DATA DO MONITORAMENTO", "NOME", "UNIDADE", "REGISTRO", "LEITO", "PULSEIRA", "PULSEIRA CORRETA", "PULSEIRA DE RISCO DE QUEDA", "PULSEIRA DE RISCO DE ALERGIA", "PAPEL / PERMANENTE", "OBSERVAÇÃO", "RESPONSÁVEL PELO LANÇAMENTO", null, "TOTAL", "SIM"),
            listOf(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 5), "Paciente Fictício Um", "UNID. FIC. ALFA", 9000001.0, 4.0, "sim", "SIM", "nao", "N/A", "PAPEL", null, "FULANO", null, "PULSEIRA", 1),
            listOf(LocalDate.of(2026, 10, 2), LocalDate.of(2026, 10, 5), "MARIA", "UNID. FIC. ALFA", 9000002.0, 5.0, "SIM", "TALVEZ", "SIM", "SIM", "PERMANENTE", null, "FULANO"),
            listOf(null, null, "Paciente Sem Registro", "UNID. FIC. ALFA", null, null, "SIM", null, null, null, null, null, "FULANO"),
            listOf(null, null, null, "UNID. FIC. ALFA", null, null, null, null, null, null, null, null, "FULANO"),
            listOf(null, null, "0", "0", "0"))
        sheet("META 02",
            listOf("NOME", "UNIDADE", "REGISTRO", "OS PROFISSIONAIS APRESENTAM-SE AO PACIENTE / ACOMPANHANTE?", "PASSAGEM DE BOLETIM / INFORMAÇÕES SOBRE A DOENÇA?", "FICHA DE TRANSIÇÃO BIOIMAGEM", "FICHA DE TRANSIÇÃO MUDANÇA DE UNIDADE", "RESPONSÁVEL PELO LANÇAMENTO"),
            listOf("Paciente Fictício Um", "UNID. FIC. ALFA", null, "SIM", "SIM", "NÃO SE APLICA", "NÃO", "FULANO"))
        sheet("META 05",
            listOf("UNIDADE", "DATA", "RESPONSÁVEL", "PROFISSIONAL", "TURNO", "ADORNO", "ANTES DO CONTATO COM O PACIENTE", "ANTES DE REALIZAÇÃO DE PROCEDIMENTO ASSÉPTICO", "APÓS RISCO DE EXPOSIÇÃO A FLUÍDOS CORPORAIS", "APÓS O CONTATO COM O PACIENTE", "APÓS CONTATO COM ÁREAS PRÓXIMAS DO PACIENTE", "TÉCNICA"),
            listOf("UNID. FIC. ALFA", LocalDate.of(2026, 10, 6), "FULANO", "TEC. EM ENFERMAGEN", "MATUTINO", "NÃO", "HIGIENIZOU COM ÁLCOOL GEL", null, null, "NÃO HIGIENIZOU", null, "TÉCNICA CORRETA"))
        ByteArrayOutputStream().also(book::write).toByteArray()
    }

    @Test fun `previa le a planilha do tablet e gravar de novo nao duplica`() {
        val audited = { jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE action = 'MONITORING_IMPORT'", Int::class.java)!! }
        val auditedBefore = audited()
        val preview = upload("/monitoring/import/preview", admin); status(preview, 200)
        val body = data(preview)
        assertEquals("FULANO", body["person"]); assertEquals("2026-10", body["competence"])
        assertEquals(2, body["patients"]); assertEquals(1, body["hygiene"])
        @Suppress("UNCHECKED_CAST") val unit = (body["units"] as List<Map<String, Any?>>).single()
        assertEquals(sector.toString(), unit["sectorId"]); assertEquals(true, unit["sure"])
        @Suppress("UNCHECKED_CAST") val issues = (body["issues"] as List<Map<String, Any?>>).map { it["message"] as String to it["blocking"] }
        assertTrue(issues.any { it.first.contains("sem número de registro") && it.second == false }, issues.toString())
        assertEquals(1, issues.count { it.first == "1 respostas NÃO SE APLICA em perguntas só SIM/NÃO ficaram em branco" && it.second == false })
        assertTrue(issues.any { it.first.contains("\"TALVEZ\"") && it.second == false }, issues.toString())
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM monitoring_entries", Int::class.java))

        val params = mapOf("competence" to "2026-10", "authorId" to collaboratorId.toString(), "units" to mapper.writeValueAsString(mapOf("UNID. FIC. ALFA" to sector)))
        val rehearsal = upload("/monitoring/import/check", admin, params); status(rehearsal, 200)
        assertEquals(3, data(rehearsal)["created"]); assertEquals(0, data(rehearsal)["unchanged"])
        @Suppress("UNCHECKED_CAST") val counted = (data(rehearsal)["units"] as List<Map<String, Any?>>).single()
        assertEquals("UNID. FIC. ALFA", counted["source"]); assertEquals(3, counted["created"])
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM monitoring_entries", Int::class.java), "o ensaio não grava")
        assertEquals(auditedBefore, audited(), "o ensaio não entra na auditoria")

        val first = upload("/monitoring/import", admin, params); status(first, 200)
        assertEquals(3, data(first)["created"]); assertEquals(0, data(first)["updated"])
        val payloads = jdbc.queryForList("SELECT payload::text FROM monitoring_entries", String::class.java).map { mapper.readTree(it) }
        assertEquals("M",payloads.single { it["data"]["record"]?.asString() == "9000002" }["data"]["name"].asString())
        val one = payloads.single { it["data"]["record"]?.asString() == "9000001" }
        assertEquals("PFU", one["data"]["name"].asString(), "LGPD: importa apenas iniciais")
        assertEquals("Pessoa Fictícia COLLABORATOR", one["createdBy"]["name"].asString())
        assertEquals("NÃO", one["data"]["answers"]["01"]["pulseira_queda"].asString())
        assertEquals("NÃO SE APLICA", one["data"]["answers"]["01"]["pulseira_alergia"].asString())
        assertEquals("SIM", one["data"]["answers"]["02"]["apresentam"].asString(), "Meta 02 sem registro casa pelo nome")
        assertEquals(collaboratorId.toString(), one["createdBy"]["id"].asString())
        assertEquals("TEC. EM ENFERMAGEM", payloads.single { it["data"]["kind"].asString() == "hygiene" }["data"]["professional"].asString())

        val checked = upload("/monitoring/import/check", admin, params); status(checked, 200)
        assertEquals(0, data(checked)["created"]); assertEquals(3, data(checked)["unchanged"])

        val again = upload("/monitoring/import", admin, params); status(again, 200)
        assertEquals(0, data(again)["created"]); assertEquals(0, data(again)["updated"]); assertEquals(3, data(again)["unchanged"])
        assertEquals(3, jdbc.queryForObject("SELECT count(*) FROM monitoring_entries", Int::class.java))
        assertEquals(auditedBefore + 2, audited())
        status(upload("/monitoring/import/preview", collaborator), 403)
        status(upload("/monitoring/import", admin, params + ("units" to "{}")), 400)
    }

    /** Meta 01 com os títulos reais da planilha do tablet e uma coluna sem pergunta no sistema. */
    private fun mini(pulseira: String?, correta: String?, placa: String?, extra: String? = null): ByteArray = XSSFWorkbook().use { book ->
        val sheet = book.createSheet("META 01")
        sheet.createRow(0).also { header ->
            listOf("UNIDADE", "REGISTRO", "NOME", "O PACIENTE USA PULSEIRA", "A PULSEIRA ESTÁ CORRETA", "PLACA DE IDENTIFICAÇÃO CORRETA", "COLUNA SEM PERGUNTA", "RESPONSÁVEL PELO LANÇAMENTO")
                .forEachIndexed { c, v -> header.createCell(c).setCellValue(v) }
        }
        sheet.createRow(1).also { row ->
            listOf("UNID. FIC. ALFA", "9100001", "Paciente Fictício Dois", pulseira, correta, placa, extra, "FULANO").forEachIndexed { c, v -> v?.let { row.createCell(c).setCellValue(it) } }
        }
        ByteArrayOutputStream().also(book::write).toByteArray()
    }

    @Test fun `recarga preenche respostas em branco sem apagar edicao da tela nem duplicar`() {
        val params = mapOf("competence" to "2026-10", "authorId" to collaboratorId.toString(), "units" to mapper.writeValueAsString(mapOf("UNID. FIC. ALFA" to sector)))
        val first = mini("SIM", null, null, "SIM")
        val preview = upload("/monitoring/import/preview", admin, file = first); status(preview, 200)
        @Suppress("UNCHECKED_CAST") val warnings = (data(preview)["issues"] as List<Map<String, Any?>>).filter { (it["message"] as String).startsWith("Colunas não reconhecidas") }
        assertEquals("Colunas não reconhecidas: COLUNA SEM PERGUNTA", warnings.single()["message"]); assertEquals(0, warnings.single()["row"])
        status(upload("/monitoring/import", admin, params, first), 200)
        // Alguém edita na tela depois da primeira carga.
        jdbc.update("UPDATE monitoring_entries SET payload = jsonb_set(payload, '{data,answers,01,pulseira}', '\"NÃO\"')")

        val second = mini(null, "SIM", "NÃO")
        val rehearsal = upload("/monitoring/import/check", admin, params, second); status(rehearsal, 200)
        assertEquals(0, data(rehearsal)["created"]); assertEquals(1, data(rehearsal)["updated"]); assertEquals(1, data(rehearsal)["filled"])
        assertEquals("NÃO", mapper.readTree(jdbc.queryForObject("SELECT payload::text FROM monitoring_entries", String::class.java))["data"]["answers"]["01"]["pulseira"].asString(), "o ensaio não grava")
        status(upload("/monitoring/import", admin, params, second), 200)
        val saved = mapper.readTree(jdbc.queryForObject("SELECT payload::text FROM monitoring_entries", String::class.java))["data"]["answers"]["01"]
        assertEquals("SIM", saved["pulseira_correta"].asString()); assertEquals("NÃO", saved["placa_identificacao"].asString())
        assertEquals("NÃO", saved["pulseira"].asString(), "branco da planilha não apaga a edição da tela")
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM monitoring_entries", Int::class.java))
        // Planilha antiga, com brancos, não apaga o que foi preenchido; e a que já foi carregada fica igual.
        val blank = upload("/monitoring/import/check", admin, params, first); status(blank, 200)
        assertEquals(1, data(blank)["updated"], "pulseira=SIM da planilha difere da edição NÃO: segue a regra de 'muda'"); assertEquals(0, data(blank)["filled"])
        val same = upload("/monitoring/import/check", admin, params, mini("NÃO", "SIM", "NÃO")); status(same, 200)
        assertEquals(1, data(same)["unchanged"]); assertEquals(0, data(same)["filled"])
    }

    @Test fun `ensinar coluna, cargas feitas e desfazer pela API`() {
        val params = mapOf("competence" to "2026-10", "authorId" to collaboratorId.toString(), "units" to mapper.writeValueAsString(mapOf("UNID. FIC. ALFA" to sector)))
        val key = "M01 COLUNA SEM PERGUNTA"
        val taught = mapper.writeValueAsString(mapOf(key to "01:pulseira_alergia"))
        val file = mini("SIM", "SIM", "SIM", "NÃO")
        @Suppress("UNCHECKED_CAST") fun columns(r: MvcResult) = data(r)["columns"] as Map<String, Any?>
        @Suppress("UNCHECKED_CAST") fun list(r: MvcResult, field: String) = columns(r)[field] as List<Map<String, Any?>>

        val before = upload("/monitoring/import/preview", admin, file = file); status(before, 200)
        assertEquals(key, list(before, "unknown").single()["key"])
        assertTrue(list(before, "pending").any { it["key"] == "01:pulseira_alergia" })
        val shown = upload("/monitoring/import/preview", admin, mapOf("columns" to taught), file); status(shown, 200)
        assertTrue(list(shown, "unknown").isEmpty())
        assertEquals(listOf("01:pulseira_alergia", true), list(shown, "taught").single().let { listOf(it["target"], it["explicit"]) })
        assertTrue(call("GET", "/monitoring/import/columns").let { status(it, 200); (mapper.readValue(it.response.contentAsString, Map::class.java)["data"] as List<*>).isEmpty() }, "ensaio não lembra")

        val load = upload("/monitoring/import", admin, params + ("columns" to taught), file); status(load, 200)
        val batchId = data(load)["batchId"] as String
        assertEquals("NÃO", mapper.readTree(jdbc.queryForObject("SELECT payload::text FROM monitoring_entries", String::class.java))["data"]["answers"]["01"]["pulseira_alergia"].asString())
        val remembered = call("GET", "/monitoring/import/columns"); status(remembered, 200)
        @Suppress("UNCHECKED_CAST") val alias = (mapper.readValue(remembered.response.contentAsString, Map::class.java)["data"] as List<Map<String, Any?>>).single()
        assertEquals(listOf(key, "01:pulseira_alergia", false), listOf(alias["key"], alias["target"], alias["ignored"]))
        assertTrue((alias["targetLabel"] as String).contains("Pulseira"))
        assertTrue(list(upload("/monitoring/import/preview", admin, file = file).also { status(it, 200) }, "unknown").isEmpty(), "a próxima planilha já vem ligada")

        // Cargas feitas
        val batches = call("GET", "/monitoring/import/batches"); status(batches, 200)
        @Suppress("UNCHECKED_CAST") val rows = mapper.readValue(batches.response.contentAsString, Map::class.java)["data"] as List<Map<String, Any?>>
        assertEquals(listOf(batchId, 1, false), rows.single().let { listOf(it["id"], it["created"], it["undone"]) })
        status(call("GET", "/monitoring/import/batches", collaborator), 403)
        status(call("POST", "/monitoring/import/batches/$batchId/undo", collaborator), 403)
        val check = call("POST", "/monitoring/import/batches/$batchId/undo/check"); status(check, 200)
        assertEquals(listOf(1, false), data(check).let { listOf(it["deleted"], it["executed"]) })
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM monitoring_entries", Int::class.java), "o ensaio não grava")
        val undone = call("POST", "/monitoring/import/batches/$batchId/undo"); status(undone, 200)
        assertEquals(listOf(1, true), data(undone).let { listOf(it["deleted"], it["executed"]) })
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM monitoring_entries", Int::class.java))
        status(call("POST", "/monitoring/import/batches/$batchId/undo"), 409)

        status(call("DELETE", "/monitoring/import/columns/$key"), 204)
        status(call("DELETE", "/monitoring/import/columns/$key"), 404)
        assertEquals(key, list(upload("/monitoring/import/preview", admin, file = file).also { status(it, 200) }, "unknown").single()["key"])
    }

    @Test fun `recarregar a planilha com outro quem lancou nao duplica os pacientes`() {
        val units = mapper.writeValueAsString(mapOf("UNID. FIC. ALFA" to sector))
        val params = { author: UUID -> mapOf("competence" to "2026-10", "authorId" to author.toString(), "units" to units, "collaboratorId" to collaboratorId.toString()) }
        val file = mini("SIM", "SIM", "SIM")
        status(upload("/monitoring/import", admin, params(collaboratorId), file), 200)
        val ids = jdbc.queryForList("SELECT id::text FROM monitoring_entries", String::class.java).toSet()
        val manager = users.save(User.create("Gestora Fictícia", "${UUID.randomUUID()}@exemplo.test", passwords.hash("senha-ficticia-123"), Role.MANAGER, null, Instant.now()))
        val again = upload("/monitoring/import", admin, params(manager.id), file); status(again, 200)
        assertEquals(0, data(again)["created"])
        assertEquals(ids, jdbc.queryForList("SELECT id::text FROM monitoring_entries", String::class.java).toSet())
    }

    @Test fun `planilha de outro sistema e recusada na previa com o aviso`() {
        val other = XSSFWorkbook().use { book ->
            book.createSheet("JANEIRO").createRow(0).createCell(0).setCellValue("SETOR")
            ByteArrayOutputStream().also(book::write).toByteArray()
        }
        val result = upload("/monitoring/import/preview", admin, file = other, name = "CHECK LIST - CIRURGIA SEGURA 2026.xlsx"); status(result, 400)
        assertTrue(result.response.contentAsString.contains("não é a do monitoramento") && result.response.contentAsString.contains("Cirurgia Segura"), result.response.contentAsString)
    }

    private fun upload(path: String, token: String, params: Map<String, String> = emptyMap(), file: ByteArray = workbook(),
        name: String = "10 OUTUBRO - MONITORAMENTO FICTICIO 2026.xlsx"): MvcResult {
        val builder = multipart("/api/v1$path").file(MockMultipartFile("file", name, "application/octet-stream", file)).contextPath("/api/v1")
        params.forEach { (k, v) -> builder.param(k, v) }
        return mvc.perform(builder.header("Authorization", "Bearer $token")).andReturn()
    }
    private fun call(method: String, path: String, token: String? = admin, body: Any? = null): MvcResult {
        val builder = request(HttpMethod.valueOf(method), "/api/v1$path").contextPath("/api/v1")
        token?.let { builder.header("Authorization", "Bearer $it") }
        body?.let { builder.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(it)) }
        return mvc.perform(builder).andReturn()
    }
    @Suppress("UNCHECKED_CAST") private fun data(r: MvcResult): Map<String, Any?> = mapper.readValue(r.response.contentAsString, Map::class.java)["data"] as Map<String, Any?>
    private fun status(r: MvcResult, expected: Int) = assertEquals(expected, r.response.status, r.response.contentAsString)
}
