package com.nsp.dashboard.monitoring.adapter.rest

import com.nsp.dashboard.TestcontainersConfiguration
import com.nsp.dashboard.identity.domain.*
import com.nsp.dashboard.identity.usecase.port.*
import com.nsp.dashboard.monitoring.domain.MonitoringMetas
import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.indicators.usecase.query.ReadIndicatorLaunchesQuery
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.apache.poi.ss.usermodel.CellType
import java.io.ByteArrayInputStream
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request
import tools.jackson.databind.ObjectMapper
import java.time.Instant
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.*

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class MonitoringAcceptanceTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper
    @Autowired lateinit var users: UserRepositoryPort
    @Autowired lateinit var passwords: PasswordHasherPort
    @Autowired lateinit var jdbc: JdbcTemplate
    @Autowired lateinit var indicators: ReadIndicatorLaunchesQuery
    @Autowired lateinit var organization: OrganizationLookupPort
    private lateinit var admin: String
    private lateinit var manager: String
    private lateinit var collaborator: String
    private lateinit var collaboratorId: UUID
    private lateinit var managerId: UUID
    private lateinit var other: String
    private lateinit var otherId: UUID
    private lateinit var sector: UUID
    private val competence = "2026-10"

    @BeforeEach fun setup() {
        jdbc.update("DELETE FROM periods"); jdbc.update("DELETE FROM sectors")
        jdbc.update("DELETE FROM monitoring_field_versions WHERE version > 1")
        fun account(role: Role): Pair<UUID, String> {
            val password = "senha-ficticia-123"
            val user = users.save(User.create("Pessoa Fictícia $role", "${UUID.randomUUID()}@exemplo.test", passwords.hash(password), role, null, Instant.now()))
            val login = call("POST", "/auth/login", null, mapOf("email" to user.email, "password" to password))
            status(login, 200)
            return user.id to (data(login)["token"] as String)
        }
        admin = account(Role.ADMIN).second
        account(Role.MANAGER).also { managerId = it.first; manager = it.second }
        account(Role.COLLABORATOR).also { collaboratorId = it.first; collaborator = it.second }
        account(Role.COLLABORATOR).also { otherId = it.first; other = it.second }
        val created = call("POST", "/sectors", admin, mapOf("name" to "Unidade Fictícia Alfa")); status(created, 201)
        sector = UUID.fromString(data(created)["id"].toString())
        status(distribute(), 200)
    }
    private fun call(method: String, path: String, token: String? = admin, body: Any? = null): MvcResult {
        val builder = request(HttpMethod.valueOf(method), "/api/v1$path").contextPath("/api/v1")
        token?.let { builder.header("Authorization", "Bearer $it") }
        body?.let { builder.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(it)) }
        return mvc.perform(builder).andReturn()
    }
    @Suppress("UNCHECKED_CAST") private fun data(r: MvcResult): Map<String, Any?> = mapper.readValue(r.response.contentAsString, Map::class.java)["data"] as Map<String, Any?>
    private fun status(r: MvcResult, expected: Int) = assertEquals(expected, r.response.status, r.response.contentAsString)
    private fun distribute(id: UUID = collaboratorId, extra: Set<UUID> = emptySet(), replace: Boolean = false, month: String = competence) = call("PUT", "/monitoring/distribution", admin, mapOf("competence" to month, "sectorId" to sector, "collaboratorId" to id, "extra" to extra, "replaceExisting" to replace))
    private fun patient() = mapOf("kind" to "patient", "competence" to competence, "sectorId" to sector, "name" to "Paciente Fictício Alfa", "record" to "FIC-17017", "monitoringDate" to "2026-10-17", "admissionDate" to "2026-10-01", "answers" to mapOf("01" to mapOf("pulseira" to "SIM"), "06" to mapOf("escala_adm" to "ALTO", "diaria" to "SIM"), "07" to mapOf("risco_adm" to "SEM RISCO", "diaria" to "SIM")))
    private fun save(id: UUID, body: Map<String, Any?> = patient(), token: String = collaborator) = call("PUT", "/monitoring/entries/$id", token, body)
    private fun unit(token: String = collaborator) = call("GET", "/monitoring/entries?competence=$competence&sectorId=$sector", token)
    private fun send(token: String = collaborator) = call("POST", "/monitoring/send", token, mapOf("competence" to competence, "sectorId" to sector))
    private fun approve(token: String = admin) = call("POST", "/monitoring/approve", token, mapOf("competence" to competence, "sectorId" to sector))
    private fun period() = organization.listPeriods(sector, 2026).single { it.month == 10 }
    private fun fixes() = data(unit())["fixes"] as List<*>
    private fun close() { status(call("PATCH", "/periods/${period().id}", admin, mapOf("status" to "CLOSED")), 200) }


    @Test fun `Meta 05 tem responsavel proprio com escopo e proibicoes HTTP sem expor pacientes`() {
        val patientId = UUID.randomUUID(); status(save(patientId), 200)
        status(save(patientId, patient() + mapOf("bed" to "FIC-HIST")), 200)
        val hygiene = mapOf<String, Any?>("kind" to "hygiene", "competence" to competence, "sectorId" to sector)
        val existing = UUID.randomUUID(); status(save(existing, hygiene), 200)
        status(call("PUT", "/monitoring/distribution", admin, mapOf("competence" to competence, "sectorId" to sector,
            "collaboratorId" to collaboratorId, "hygieneResponsible" to otherId, "extra" to setOf(otherId))), 200)
        status(call("GET", "/monitoring/me?competence=$competence", other), 200)
        val scoped = unit(other); status(scoped, 200)
        assertEquals(true, data(scoped)["hygieneOnly"])
        assertFalse(scoped.response.contentAsString.contains("FIC-17017"))
        assertFalse(scoped.response.contentAsString.contains("FIC-HIST"))
        assertEquals(setOf("05"), ((data(scoped)["progress"] as Map<*, *>)["metas"] as Map<*, *>).keys)
        status(call("GET", "/monitoring/entries?competence=$competence&sectorId=$sector&kind=patient", other), 403)
        status(save(UUID.randomUUID(), patient(), other), 403)
        status(save(patientId, patient(), other), 403)
        status(call("DELETE", "/monitoring/entries/$patientId", other), 403)
        status(send(other), 403)
        status(call("PUT", "/monitoring/indicator-choice", other, mapOf("competence" to competence, "sectorId" to sector, "meta" to "05", "questionKey" to "adesao")), 403)
        status(save(UUID.randomUUID(), hygiene), 403)
        val own = UUID.randomUUID(); status(save(own, hygiene, other), 200)
        status(save(own, hygiene + mapOf("adornment" to "SIM"), other), 200)
        status(save(existing, hygiene + mapOf("adornment" to "SIM"), other), 403)
        status(save(UUID.randomUUID()), 200)
        assertTrue(unit().response.contentAsString.contains(own.toString()))
        status(send(), 200)
    }
    @Test fun `copia mensal pela API nao leva atribuicao da Meta 05`() {
        status(call("PUT", "/monitoring/distribution", admin, mapOf("competence" to competence, "sectorId" to sector,
            "collaboratorId" to collaboratorId, "hygieneResponsible" to otherId)), 200)
        val copied = call("POST", "/monitoring/distribution/copy", admin, mapOf("competence" to "2026-11"))
        status(copied, 200)
        assertTrue(mapper.readTree(copied.response.contentAsString)["data"].single()["hygieneResponsible"].isNull)
    }
    private fun usage(token: String = admin) = data(call("GET", "/monitoring/offline-usage?competence=$competence", token))
    @Test fun `uso offline conta por unidade e pessoa o ultimo envio e nao traz paciente`() {
        val offlineId = UUID.randomUUID(); val directId = UUID.randomUUID(); val fixedId = UUID.randomUUID()
        status(save(offlineId, patient() + mapOf("offline" to true, "deviceAt" to "2026-10-17T08:00:00Z")), 200)
        status(save(directId, patient() + mapOf("offline" to false)), 200)
        status(save(fixedId), 200)
        assertEquals(true, jdbc.queryForObject("SELECT offline FROM monitoring_entries WHERE id = ?", Boolean::class.java, offlineId))
        assertNotNull(jdbc.queryForObject("SELECT device_at FROM monitoring_entries WHERE id = ?", java.sql.Timestamp::class.java, offlineId))
        assertEquals(listOf(false, false), listOf(directId, fixedId).map { jdbc.queryForObject("SELECT offline FROM monitoring_entries WHERE id = ?", Boolean::class.java, it) })
        // A correção enviada pela fila marca; a seguinte, direta, desmarca (vale o último envio).
        status(save(fixedId, patient() + mapOf("bed" to "FIC-1", "offline" to true)), 200)
        var result = usage()
        assertEquals(3, result["total"]); assertEquals(2, result["offline"])
        val unit = (result["units"] as List<*>).single() as Map<*, *>
        assertEquals("Unidade Fictícia Alfa", unit["sectorName"]); assertEquals(3, unit["total"]); assertEquals(2, unit["offline"])
        val person = (unit["people"] as List<*>).single() as Map<*, *>
        assertEquals("Pessoa Fictícia COLLABORATOR", person["name"]); assertEquals(3, person["total"]); assertEquals(2, person["offline"])
        assertFalse(call("GET", "/monitoring/offline-usage?competence=$competence", admin).response.contentAsString.contains("FIC-17017"))
        status(save(fixedId, patient() + mapOf("bed" to "FIC-2")), 200)
        result = usage(); assertEquals(1, result["offline"])
        status(call("DELETE", "/monitoring/entries/$offlineId", collaborator), 200)
        result = usage(); assertEquals(2, result["total"]); assertEquals(0, result["offline"])
    }
    @Test fun `uso offline exige a permissao do Painel e respeita o escopo`() {
        status(save(UUID.randomUUID(), patient() + mapOf("offline" to true)), 200)
        status(call("GET", "/monitoring/offline-usage?competence=$competence", collaborator), 403)
        status(call("GET", "/monitoring/offline-usage?competence=$competence", manager), 200)
        status(call("GET", "/monitoring/offline-usage?competence=2026-13", admin), 400)
        assertEquals(1, (usage(manager)["units"] as List<*>).size)
    }
    @Test fun `LGPD gestor exporta xlsx completo com iniciais total e auditoria`() {
        val saved = save(UUID.randomUUID()); status(saved, 200)
        assertEquals("PFA", data(saved)["name"], "LGPD: PUT retorna iniciais")
        assertEquals("PFA", jdbc.queryForObject("SELECT payload #>> '{data,name}' FROM monitoring_entries", String::class.java))
        val result = call("GET", "/monitoring/export?competence=$competence", manager)
        assertEquals(200, result.response.status)
        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", result.response.contentType)
        assertEquals("attachment; filename=\"monitoramento-2026-10.xlsx\"", result.response.getHeader("Content-Disposition"))
        XSSFWorkbook(ByteArrayInputStream(result.response.contentAsByteArray)).use { workbook ->
            assertEquals(listOf("Resumo", "Meta 01 · Identificação", "Meta 02 · Comunicação", "Meta 03 · Medicação",
                "Meta 06 · Queda", "Meta 07 · Lesão por pressão", "Higiene das mãos", "Correções"),
                (0 until workbook.numberOfSheets).map { workbook.getSheetName(it) })
            val summary = workbook.getSheetAt(0)
            assertTrue(summary.getRow(0).getCell(0).stringCellValue.contains("Monitoramento das metas"))
            assertEquals("Total do hospital", summary.getRow(summary.lastRowNum).getCell(0).stringCellValue)
            assertEquals(1.0, summary.getRow(summary.lastRowNum).getCell(3).numericCellValue)
            assertEquals("Em andamento", summary.getRow(3).getCell(2).stringCellValue)
            val patients = workbook.getSheetAt(1)
            val header = patients.getRow(0).toList().associate { it.stringCellValue to it.columnIndex }
            val patient = patients.getRow(1)
            assertEquals("PFA", patient.getCell(header.getValue("Paciente")).stringCellValue)
            assertEquals("FIC-17017", patient.getCell(header.getValue("Registro")).stringCellValue)
            val admission = patient.getCell(header.getValue("Data de admissão"))
            assertEquals(CellType.NUMERIC, admission.cellType)
            assertEquals("dd/mm/yyyy", admission.cellStyle.dataFormatString)
            assertEquals("2026-10-01", admission.localDateTimeCellValue.toLocalDate().toString())
            val compliance = patient.getCell(header.getValue("Conformidade"))
            assertEquals(1.0, compliance.numericCellValue)
            assertEquals("0.0%", compliance.cellStyle.dataFormatString)
            assertEquals(1, patients.paneInformation.horizontalSplitPosition.toInt())
            assertTrue(patients.ctWorksheet.isSetAutoFilter)
        }
        val audit = jdbc.queryForList("SELECT resource, details, user_id, period_month, period_year FROM audit_logs WHERE action = 'MONITORING_EXPORT' ORDER BY created_at DESC LIMIT 1").single()
        assertEquals("Monitoramento", audit["resource"])
        assertEquals("Exportou a planilha de outubro/2026 (1 unidades, 1 pacientes, 0 observações)", audit["details"])
        assertEquals(managerId, audit["user_id"])
        assertEquals(10, audit["period_month"]); assertEquals(2026, audit["period_year"])
    }

    @Test fun `exportacao recusa colaborador e competencia invalida sem auditar`() {
        val before = jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE action = 'MONITORING_EXPORT'", Int::class.java)
        status(call("GET", "/monitoring/export?competence=$competence", collaborator), 403)
        status(call("GET", "/monitoring/export?competence=2026-13", manager), 400)
        assertEquals(before, jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE action = 'MONITORING_EXPORT'", Int::class.java))
    }

    @Test fun `exportacao sem distribuicao abre com resumo explicativo`() {
        val result = call("GET", "/monitoring/export?competence=2025-01", manager)
        assertEquals(200, result.response.status)
        XSSFWorkbook(ByteArrayInputStream(result.response.contentAsByteArray)).use { workbook ->
            assertEquals(8, workbook.numberOfSheets)
            assertEquals("Nenhuma unidade distribuída", workbook.getSheetAt(0).getRow(2).getCell(0).stringCellValue)
        }
    }

    @Test fun `CA6 PUT repetido e concorrente nao duplica nem cria historico e ignora autoria do aparelho`() {
        val id = UUID.randomUUID()
        val payload = patient() + mapOf("createdBy" to mapOf("id" to otherId), "createdAt" to "2000-01-01T00:00:00Z")
        val first = save(id, payload); status(first, 200)
        val second = save(id, payload); status(second, 200); assertEquals(data(first), data(second))
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM monitoring_entries", Int::class.java))
        assertTrue(fixes().isEmpty())
        assertEquals(collaboratorId.toString(), (data(first)["createdBy"] as Map<*, *>)["id"])
        val pool = Executors.newFixedThreadPool(2)
        try {
            val another = UUID.randomUUID()
            val results = pool.invokeAll(List(2) { Callable { save(another) } }).map { it.get() }
            results.forEach { status(it, 200) }; assertEquals(data(results[0]), data(results[1]))
            assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM monitoring_entries", Int::class.java))
        } finally { pool.shutdownNow() }
    }
    @Test fun `colaborador tem apenas monitoramento e escopo atribuido incluindo acesso extra`() {
        for (route in listOf("/reports/dashboard?year=2026", "/reports/monthly?year=2026", "/sectors", "/users", "/periods", "/permissions", "/monitoring/panel?competence=$competence", "/monitoring/distribution?competence=$competence")) status(call("GET", route, collaborator), 403)
        status(unit(other), 403); status(save(UUID.randomUUID(), token = other), 403); status(send(other), 403)
        status(call("GET", "/users/me", collaborator), 200)
        val me =call("GET", "/monitoring/me?competence=$competence", collaborator); status(me, 200)
        assertTrue(me.response.contentAsString.contains(sector.toString()))
        status(distribute(extra = setOf(otherId)), 200); status(unit(other), 200)
        val id = UUID.randomUUID(); status(save(id), 200)
        status(save(id, patient() + ("bed" to "FIC-B"), other), 403)
        status(save(UUID.randomUUID(), token = other), 200)
    }
    @Test fun `envio abaixo da quota vai para aprovacao e so a aprovacao materializa os indicadores`() {
        val id = UUID.randomUUID(); status(save(id), 200); status(send(), 200)
        assertNull(indicators.byPeriod(IndicatorKind.COMPLIANCE, period().id))
        assertEquals(false, data(unit())["approved"] != null)
        status(approve(collaborator), 403); status(approve(manager), 403); status(approve(), 200)
        assertEquals("Pessoa Fictícia ADMIN", (data(unit())["approved"] as Map<*, *>)["byName"])
        assertEquals(100.0, indicators.byPeriod(IndicatorKind.COMPLIANCE, period().id)!!.values["completeWristband"])
        assertEquals(100.0, indicators.byPeriod(IndicatorKind.FALL_RISK, period().id)!!.values["highRisk"])
        assertEquals(100.0, indicators.byPeriod(IndicatorKind.PRESSURE_INJURY, period().id)!!.values["notAssessed"])
        assertNull(indicators.byPeriod(IndicatorKind.PRESSURE_INJURY, period().id)!!.values["mediumRisk"])
        val updated = patient() + mapOf("bed" to "FIC-B", "monitoringDate" to "2026-10-18", "admissionDate" to "2026-10-02", "answers" to mapOf("01" to mapOf("pulseira" to "NÃO")))
        status(save(id, updated), 422)
        status(save(id, updated + ("reason" to "Conferido no prontuário fictício")), 200)
        assertNull(data(unit())["approved"]); assertEquals(100.0, indicators.byPeriod(IndicatorKind.COMPLIANCE, period().id)!!.values["completeWristband"])
        status(approve(), 200)
        assertEquals(0.0, indicators.byPeriod(IndicatorKind.COMPLIANCE, period().id)!!.values["completeWristband"])
        val fixes = fixes().map { it as Map<*, *> }
        assertTrue(fixes.all { it["afterSend"] == true && it["userId"] == collaboratorId.toString() && it["userName"] == "Pessoa Fictícia COLLABORATOR" })
        assertEquals(setOf("bed", "admissionDate", "monitoringDate", "answers.01.pulseira", "answers.06.escala_adm", "answers.06.diaria", "answers.07.risco_adm", "answers.07.diaria"), fixes.map { it["field"] }.toSet())
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM indicator_monitoring_sources", Int::class.java))
        status(send(), 200)
        assertTrue(jdbc.queryForList("SELECT details FROM audit_logs WHERE details = 'Conformidade calculada a partir dos lançamentos do monitoramento'").isNotEmpty())
    }
    @Test fun `observacao de higiene persiste e materializa oportunidades com historico por momento`() {
        val id = UUID.randomUUID()
        val body = mapOf("kind" to "hygiene", "competence" to competence, "sectorId" to sector, "monitoringDate" to "2026-10-17", "professional" to "ENFERMEIRA(O)", "shift" to "MATUTINO", "adornment" to "SIM", "technique" to "NÃO SE APLICA", "moments" to mapOf("antes_contato" to "HIGIENIZOU COM ÁLCOOL GEL", "apos_contato" to "NÃO HIGIENIZOU"))
        status(save(id, body), 200); status(send(), 200); status(approve(), 200)
        assertEquals(50.0, indicators.byPeriod(IndicatorKind.COMPLIANCE, period().id)!!.values["handHygieneAdherence"])
        val updated = body + mapOf("moments" to mapOf("antes_contato" to "HIGIENIZOU COM ÁLCOOL GEL"), "reason" to "Conferido na ficha fictícia")
        status(save(id, updated), 200); status(approve(), 200)
        val fix = fixes().single() as Map<*, *>
        assertEquals("Após o contato com o paciente", fix["question"]); assertEquals(true, fix["afterSend"])
        assertEquals(100.0, indicators.byPeriod(IndicatorKind.COMPLIANCE, period().id)!!.values["handHygieneAdherence"])
    }
    @Test fun `gestor cria em seu nome edita proprio antes do envio e exige justificativa para outro`() {
        val id = UUID.randomUUID(); val created = save(id, token = manager); status(created, 200)
        assertEquals(managerId.toString(), (data(created)["createdBy"] as Map<*, *>)["id"])
        status(save(id, patient() + ("bed" to "FIC-A"), manager), 200)
        val collaboratorEntry = UUID.randomUUID(); status(save(collaboratorEntry), 200)
        status(save(collaboratorEntry, patient() + ("bed" to "FIC-B"), manager), 422)
        status(save(collaboratorEntry, patient() + mapOf("bed" to "FIC-B", "reason" to "Conferido em ficha fictícia"), manager), 200)
        status(call("DELETE", "/monitoring/entries/$collaboratorEntry", manager), 422)
        status(send(manager), 403)
        status(call("GET", "/monitoring/panel?competence=$competence", manager), 200)
    }
    @Test fun `competencia fechada bloqueia salvar excluir enviar exceto ADMIN`() {
        val id = UUID.randomUUID(); status(save(id), 200); close()
        status(save(UUID.randomUUID()), 423); status(save(id, patient() + ("bed" to "FIC-B"), manager), 423)
        status(call("DELETE", "/monitoring/entries/$id", collaborator), 423); status(send(), 423)
        status(save(id, patient() + mapOf("bed" to "FIC-B", "reason" to "Correção administrativa fictícia"), admin), 200)
        status(send(admin), 200); status(approve(), 200)
        status(call("DELETE", "/monitoring/entries/$id?reason=Correção%20administrativa%20fictícia", admin), 200)
        assertTrue(data(unit())["entries"] == emptyList<Any>())
        // A exclusão devolve para aprovação; o Dashboard só zera quando aprova de novo.
        assertEquals(100.0, indicators.byPeriod(IndicatorKind.COMPLIANCE, period().id)!!.values["completeWristband"])
        status(approve(), 200)
        assertNull(indicators.byPeriod(IndicatorKind.COMPLIANCE, period().id)!!.values["completeWristband"])
    }
    @Test fun `exclusao logica idempotente preserva historico e inclui nao aplicavel`() {
        val id = UUID.randomUUID(); status(save(id), 200)
        status(save(id, patient() + ("notApplicable" to mapOf("01" to true))), 200)
        assertEquals("notApplicable.01", (fixes().single() as Map<*, *>)["field"])
        status(call("DELETE", "/monitoring/entries/$id", collaborator), 200)
        status(call("DELETE", "/monitoring/entries/$id", collaborator), 200)
        assertEquals(2, fixes().size)
        assertTrue(fixes().any { (it as Map<*, *>)["question"] == "Lançamento excluído" })
        status(save(id), 409)
    }
    @Test fun `id nao pode migrar de unidade ou competencia e quotas nao aceitam valores invalidos`() {
        val id = UUID.randomUUID(); status(save(id), 200)
        status(distribute(month = "2026-11"), 200)
        status(save(id, patient() + ("competence" to "2026-11")), 409)
        status(call("PUT", "/monitoring/distribution", admin, mapOf("competence" to competence, "sectorId" to sector, "collaboratorId" to collaboratorId, "quotas" to (MonitoringMetas.defaultQuotas + ("05" to 201)))), 400)
        status(distribute(otherId), 409)
        status(distribute(otherId, replace = true), 200)
        status(unit(), 403); status(unit(other), 200)
    }
    @Test fun `campos versionados devolvem changes auditam e rejeitam exclusao travas e colaborador`() {
        val original = call("GET", "/monitoring/fields", collaborator); status(original, 200)
        val data = data(original)
        val metas = (data["metas"] as Map<*, *>).mapKeys { it.key.toString() }.mapValues { (_, qs) -> (qs as List<*>).map { it as Map<*, *> } }
        status(call("PUT", "/monitoring/fields", collaborator, data), 403)
        status(call("PUT", "/monitoring/fields", manager, data + ("metas" to (metas + ("01" to metas.getValue("01").drop(1))))), 400)
        val locked = metas.getValue("06").map { if (it["key"] == "diaria") it + ("type" to "text") else it }
        status(call("PUT", "/monitoring/fields", manager, data + ("metas" to (metas + ("06" to locked)))), 400)
        val updated = metas.getValue("01").map { if (it["key"] == "pulseira") it + ("text" to "Pulseira conferida") else it }
        val saved = call("PUT", "/monitoring/fields", manager, data + ("metas" to (metas + ("01" to updated)))); status(saved, 200)
        assertEquals(2, (data(saved)["version"] as Number).toInt()); assertTrue((data(saved)["changes"] as List<*>).isNotEmpty())
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM monitoring_field_versions", Int::class.java))
        status(call("PUT", "/monitoring/fields", manager, data), 409)
    }
    @Test fun `falha na auditoria reverte aprovacao e indicadores atomicamente`() {
        val id = UUID.randomUUID(); status(save(id), 200); status(send(), 200); status(approve(), 200)
        status(save(id, patient() + mapOf("bed" to "FIC-B", "reason" to "Conferido na ficha fictícia")), 200)
        val before = indicators.byPeriod(IndicatorKind.COMPLIANCE, period().id)
        jdbc.execute("CREATE FUNCTION reject_fictitious_monitoring_audit() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN IF NEW.resource = ''ComplianceIndicator'' AND NEW.details = ''Conformidade calculada a partir dos lançamentos do monitoramento'' THEN RAISE EXCEPTION ''Falha fictícia''; END IF; RETURN NEW; END'")
        jdbc.execute("CREATE TRIGGER reject_fictitious_monitoring_audit BEFORE INSERT ON audit_logs FOR EACH ROW EXECUTE FUNCTION reject_fictitious_monitoring_audit()")
        try {
            status(approve(), 500)
            assertNull(data(unit())["approved"]); assertEquals(before, indicators.byPeriod(IndicatorKind.COMPLIANCE, period().id))
        } finally {
            jdbc.execute("DROP TRIGGER reject_fictitious_monitoring_audit ON audit_logs")
            jdbc.execute("DROP FUNCTION reject_fictitious_monitoring_audit()")
        }
    }
    @Test fun `copiar mes anterior preserva quotas e acesso mas nao copia envio`() {
        val copied = call("POST", "/monitoring/distribution/copy", admin, mapOf("competence" to "2026-11")); status(copied, 200)
        val next = call("GET", "/monitoring/entries?competence=2026-11&sectorId=$sector", collaborator); status(next, 200)
        assertNull(data(next)["sent"]); assertEquals(emptyList<Any>(), data(next)["entries"])
        assertEquals(MonitoringMetas.defaultQuotas, data(next)["quotas"])
    }
    @Test fun `R15 lote usado pela importacao METAS preserva monitoramento e campos sem dados`() {
        val id = UUID.randomUUID(); status(save(id), 200); status(send(), 200); status(approve(), 200)
        for ((route, kind, values) in listOf(
            Triple("compliance", IndicatorKind.COMPLIANCE, listOf("completeWristband", "patientCommunication", "medicationIdentified", "handHygieneAdherence", "fallRiskAssessment", "pressureInjuryRiskAssessment")),
            Triple("fall-risk-assessments", IndicatorKind.FALL_RISK, listOf("assessedOnAdmission", "highRisk", "mediumRisk", "lowRisk")),
            Triple("pressure-injury-risk-assessments", IndicatorKind.PRESSURE_INJURY, listOf("assessedOnAdmission", "veryHigh", "highRisk", "mediumRisk", "lowRisk", "moderateRisk", "notAssessed")))) {
            val before = indicators.byPeriod(kind, period().id)!!
            val actualRoute = when(kind) { IndicatorKind.COMPLIANCE -> "compliance"; IndicatorKind.FALL_RISK -> "fall-risk"; else -> "pressure-injury" }
            val imported = call("POST", "/indicators/$actualRoute/batch", admin, mapOf("items" to listOf(mapOf("periodId" to period().id, "sectorId" to sector) + values.associateWith { 13.0 })))
            status(imported, 200)
            assertEquals(0, data(imported)["updated"]); assertTrue(imported.response.contentAsString.contains("MONITORING_PRESERVED"))
            assertEquals(before, indicators.byPeriod(kind, period().id))
        }
    }
}
