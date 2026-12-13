package com.nsp.dashboard.files.adapter.rest

import com.nsp.dashboard.TestcontainersConfiguration
import com.nsp.dashboard.identity.domain.*
import com.nsp.dashboard.identity.usecase.port.*
import com.nsp.dashboard.files.domain.SpreadsheetMessages
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import tools.jackson.databind.ObjectMapper
import tools.jackson.databind.JsonNode
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.UUID
import kotlin.test.*

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class FilesAcceptanceTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper
    @Autowired lateinit var jdbc: JdbcTemplate
    @Autowired lateinit var users: UserRepositoryPort
    @Autowired lateinit var passwords: PasswordHasherPort
    @Autowired lateinit var permissions: PermissionRepositoryPort
    private lateinit var token: String
    private lateinit var sector: UUID
    private lateinit var period: UUID
    @BeforeEach fun setup() {
        jdbc.update("DELETE FROM periods"); jdbc.update("DELETE FROM sectors")
        jdbc.update("DELETE FROM classifications"); jdbc.update("DELETE FROM professional_categories")
        sector = UUID.randomUUID(); period = UUID.randomUUID()
        seedSector("Ala Fictícia", sector, period)
        jdbc.update("INSERT INTO classifications(id,name,active,created_at,updated_at) VALUES (?,'Classe Fictícia',true,now(),now())",UUID.randomUUID())
        jdbc.update("INSERT INTO professional_categories(id,name,active,created_at,updated_at) VALUES (?,'Categoria Fictícia',true,now(),now())",UUID.randomUUID())
        val password = "senha-ficticia-123"
        val u = users.save(User.create("Importador Fictício", "${UUID.randomUUID()}@exemplo.test", passwords.hash(password), Role.ADMIN, null, Instant.now()))
        val result = mvc.perform(post("/api/v1/auth/login").contextPath("/api/v1").contentType("application/json")
            .content(mapper.writeValueAsString(mapOf("email" to u.email,"password" to password)))).andReturn()
        token = json(result)["data"]["token"].asString()
    }
    private fun seedSector(name: String, id: UUID = UUID.randomUUID(), periodId: UUID = UUID.randomUUID()) {
        jdbc.update("INSERT INTO sectors(id,name,active,created_at,updated_at) VALUES (?,?,true,now(),now())",id,name)
        jdbc.update("INSERT INTO periods(id,sector_id,month,year,status,active,created_at,updated_at) VALUES (?,?,1,2030,'OPEN',true,now(),now())",periodId,id)
    }
    private fun spreadsheet(names: List<String> = listOf("Ala Fictícia"), modify: (XSSFWorkbook) -> Unit = {}): ByteArray = XSSFWorkbook().use { workbook ->
        fun add(name: String, header: List<String>, rowValues: List<String>) {
            val s = workbook.createSheet(name); val h = s.createRow(0)
            header.forEachIndexed { i,v -> h.createCell(i).setCellValue(v) }
            names.forEachIndexed { index,n -> val r=s.createRow(index+1); (listOf(n)+rowValues).forEachIndexed { i,v -> r.createCell(i).setCellValue(v) } }
        }
        add("NOTIFICACOES",listOf("SETOR NOTIFICADOR","SETOR NOTIFICADO","CATEGORIA DO PROFISSIONAL NOTIFICADOR","CLASSIFICACAO DO EVENTO","DESCRICAO DO EVENTO COMPLEMENTAR"),listOf("", "Categoria Fictícia", "Classe Fictícia", "Descrição Fictícia"))
        names.forEachIndexed { index, name -> workbook.getSheet("NOTIFICACOES").getRow(index + 1).getCell(1).setCellValue(name) }
        add("METAS",listOf("UNIDADE"),listOf("91","92","93","94","95","96","97","98"))
        add("RISCO QUEDA",listOf("UNIDADE"),listOf("10","20","30","3","4"))
        add("RISCO LP",listOf("UNIDADE"),listOf("5","10","15","20","25","30","2","4"))
        add("EVENTOS ADVERSOS",listOf("SETOR","Casos","Notificações"),listOf("5","12"))
        modify(workbook)
        ByteArrayOutputStream().use { output -> workbook.write(output); output.toByteArray() }
    }
    private fun upload(bytes: ByteArray, preview: Boolean = false, auth: String = token, month: String? = "1", blocks: String? = null): MvcResult {
        val request = multipart("/api/v1/files/spreadsheet-import${if (preview) "/preview" else ""}").contextPath("/api/v1")
            .file(MockMultipartFile("file","ficticia.xlsx","application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",bytes))
            .param("year","2030").header("Authorization","Bearer $auth")
        month?.let { request.param("month",it) }
        blocks?.let { request.param("blocks",it) }
        return mvc.perform(request).andReturn()
    }
    private fun json(result: MvcResult) = mapper.readTree(result.response.contentAsString)
    private fun data(result: MvcResult): JsonNode { status(result,200); return json(result)["data"] }
    private fun status(result: MvcResult, expected: Int) = assertEquals(expected,result.response.status,result.response.contentAsString)
    private fun count(table: String) = jdbc.queryForObject("SELECT count(*) FROM $table",Long::class.java)!!
    private val notificationTables = listOf("notification_totals","self_notifications","notifications_by_classification","notifications_by_professional_category","notifications_by_description")
    private val indicatorTables = listOf("compliance_indicators","fall_risk_assessments","pressure_injury_risk_assessments")
    private fun XSSFWorkbook.drop(vararg names: String) = names.forEach { removeSheetAt(getSheetIndex(it)) }
    /** Como o modelo baixado: a aba fica, só com a linha dos títulos. */
    private fun XSSFWorkbook.empty(vararg names: String) = names.forEach { name -> getSheet(name).let { sheet -> (sheet.lastRowNum downTo 1).forEach { i -> sheet.getRow(i)?.let(sheet::removeRow) } } }
    private fun blocks(node: JsonNode, field: String) = node[field].toList().map { it.asString() }
    @Test fun `carga modular so com a aba de notificacoes`() {
        val bytes = spreadsheet { it.drop("METAS","RISCO QUEDA","RISCO LP","EVENTOS ADVERSOS") }
        val plan = data(upload(bytes, preview = true))
        assertEquals(listOf("NOTIFICATIONS"), blocks(plan,"availableBlocks")); assertEquals(listOf("NOTIFICATIONS"), blocks(plan,"selectedBlocks"))
        assertTrue(plan["pending"].isEmpty, plan["pending"].toString())
        val result = data(upload(bytes))
        assertEquals(listOf("NOTIFICATIONS"), blocks(result,"selectedBlocks")); assertEquals(5, result["blocks"].size())
        for (table in notificationTables) assertEquals(1L,count(table),table)
        for (table in indicatorTables + "adverse_events") assertEquals(0L,count(table),table)
    }
    @Test fun `carga modular so com a aba de eventos adversos`() {
        val result = data(upload(spreadsheet { it.drop("NOTIFICACOES","METAS","RISCO QUEDA","RISCO LP") }))
        assertEquals(listOf("ADVERSE_EVENTS"), blocks(result,"availableBlocks")); assertTrue(result["pending"].isEmpty, result["pending"].toString())
        assertEquals(1L,count("adverse_events"))
        for (table in indicatorTables + notificationTables) assertEquals(0L,count(table),table)
    }
    @Test fun `caso real notificacoes e eventos adversos com metas e riscos vazios`() {
        val bytes = spreadsheet { it.empty("METAS","RISCO QUEDA","RISCO LP") }
        val plan = data(upload(bytes, preview = true))
        assertEquals(listOf("NOTIFICATIONS","ADVERSE_EVENTS"), blocks(plan,"availableBlocks")); assertEquals(listOf("NOTIFICATIONS","ADVERSE_EVENTS"), blocks(plan,"selectedBlocks"))
        assertTrue(plan["pending"].isEmpty, plan["pending"].toString())
        assertEquals(setOf("NOTIFICATIONS","ADVERSE_EVENTS"), plan["sectors"][0]["blocks"].properties().map { it.key }.toSet())
        val result = data(upload(bytes))
        assertEquals(6, result["blocks"].sumOf { it["created"].asInt() })
        assertTrue(result["blocks"].filter { it["block"].asString() in setOf("COMPLIANCE","FALL_RISK","PRESSURE_INJURY") }.all { it["created"].asInt() + it["updated"].asInt() == 0 })
        for (table in indicatorTables) assertEquals(0L,count(table),table)
        assertEquals(1L,count("adverse_events")); assertEquals(1L,count("notification_totals"))
    }
    @Test fun `nenhuma aba com dado e recusada`() {
        val result = upload(spreadsheet { it.empty("NOTIFICACOES","METAS","RISCO QUEDA","RISCO LP","EVENTOS ADVERSOS") }, preview = true)
        status(result,400)
        val field = json(result)["error"]["details"]["fields"][0]
        assertEquals("EMPTY",field["kind"].asString()); assertTrue(field["message"].asString().startsWith(SpreadsheetMessages.NO_DATA))
    }
    @Test fun `blocks escolhe uma aba e so ela e gravada e so a permissao dela e exigida`() {
        val keep = setOf("COMPLIANCE_INDICATOR_CREATE")
        val revoked = permissions.findByRole(Role.ADMIN).filter { it.name.endsWith("_CREATE") && it.name !in keep &&
            (it.name.contains("NOTIFICATION") || it.name.contains("RISK") || it.name.contains("INJURY") || it.name.contains("ADVERSE")) }
        assertTrue(revoked.any { it.name == "ADVERSE_EVENT_CREATE" } && revoked.any { it.name == "NOTIFICATION_TOTAL_CREATE" })
        revoked.forEach { permissions.revoke(Role.ADMIN, it.id) }
        try {
            status(upload(spreadsheet()),403)
            val plan = data(upload(spreadsheet(), preview = true, blocks = "compliance"))
            assertEquals(listOf("NOTIFICATIONS","COMPLIANCE","FALL_RISK","PRESSURE_INJURY","ADVERSE_EVENTS"), blocks(plan,"availableBlocks"))
            assertEquals(listOf("COMPLIANCE"), blocks(plan,"selectedBlocks")); assertEquals(0, plan["summary"]["notificationRows"].asInt())
            val result = data(upload(spreadsheet(), blocks = "COMPLIANCE"))
            assertEquals(listOf("COMPLIANCE"), blocks(result,"selectedBlocks"))
            assertEquals(1, result["blocks"].single { it["block"].asString() == "COMPLIANCE" }["created"].asInt())
            assertEquals(1L,count("compliance_indicators"))
            for (table in listOf("fall_risk_assessments","pressure_injury_risk_assessments","adverse_events") + notificationTables) assertEquals(0L,count(table),table)
        } finally { revoked.forEach { permissions.grant(Role.ADMIN, it.id) } }
    }
    @Test fun `planilha antiga com lixo em METAS carrega sem a aba e sem escolha da o erro dela`() {
        val bytes = spreadsheet { it.getSheet("METAS").getRow(1).getCell(2).setCellValue("abc") }
        val refused = upload(bytes); status(refused,400)
        val field = json(refused)["error"]["details"]["fields"][0]
        assertEquals("BAD_NUMBER", field["kind"].asString()); assertEquals("COMPLIANCE", field["block"].asString())
        assertEquals(listOf("NOTIFICATIONS","COMPLIANCE","FALL_RISK","PRESSURE_INJURY","ADVERSE_EVENTS"), blocks(field,"availableBlocks"))
        status(upload(bytes, blocks = "COMPLIANCE,NOTIFICATIONS"),400)
        val plan = data(upload(bytes, preview = true, blocks = "NOTIFICATIONS,ADVERSE_EVENTS"))
        assertEquals("COMPLIANCE", plan["blockProblems"].single()["block"].asString())
        val result = data(upload(bytes, blocks = "NOTIFICATIONS,ADVERSE_EVENTS"))
        assertEquals(listOf("NOTIFICATIONS","ADVERSE_EVENTS"), blocks(result,"selectedBlocks"))
        assertEquals("METAS, linha 2, coluna C", result["blockProblems"].single()["field"].asString())
        for (table in notificationTables + "adverse_events") assertEquals(1L,count(table),table)
        for (table in indicatorTables) assertEquals(0L,count(table),table)
    }
    @Test fun `blocks com nome desconhecido ou sem nenhuma aba com dado e recusado no campo blocks`() {
        val real = spreadsheet { it.empty("METAS","RISCO QUEDA","RISCO LP") }
        for (preview in listOf(true, false)) {
            val unknown = upload(real, preview = preview, blocks = "NOTIFICATIONS,METAS"); status(unknown,400)
            assertEquals("blocks", json(unknown)["error"]["details"]["fields"][0]["field"].asString())
            val none = upload(real, preview = preview, blocks = "COMPLIANCE, FALL_RISK"); status(none,400)
            val field = json(none)["error"]["details"]["fields"][0]
            assertEquals("VALIDATION_ERROR", json(none)["error"]["code"].asString())
            assertEquals("blocks", field["field"].asString()); assertEquals(SpreadsheetMessages.NO_SELECTED_DATA, field["message"].asString())
        }
        for (table in indicatorTables + notificationTables + "adverse_events") assertEquals(0L,count(table),table)
    }
    @Test fun `R15 importar METAS e riscos preserva mes enviado pelo monitoramento e informa origem`() {
        val collaborator = users.save(User.create("Colaborador Fictício", "${UUID.randomUUID()}@exemplo.test", passwords.hash("senha-ficticia-123"), Role.COLLABORATOR, null, Instant.now()))
        fun monitoring(method: String, route: String, body: Any): MvcResult = mvc.perform(
            request(org.springframework.http.HttpMethod.valueOf(method), "/api/v1/monitoring$route").contextPath("/api/v1")
                .header("Authorization", "Bearer $token").contentType("application/json").content(mapper.writeValueAsString(body))
        ).andReturn()
        status(monitoring("PUT", "/distribution", mapOf("competence" to "2030-01", "sectorId" to sector, "collaboratorId" to collaborator.id)), 200)
        status(monitoring("PUT", "/entries/${UUID.randomUUID()}", mapOf("kind" to "patient", "competence" to "2030-01", "sectorId" to sector, "name" to "Paciente Fictício Alfa", "record" to "FIC-203001", "answers" to mapOf("01" to mapOf("pulseira" to "SIM")))), 200)
        status(monitoring("POST", "/send", mapOf("competence" to "2030-01", "sectorId" to sector)), 200)
        status(monitoring("POST", "/approve", mapOf("competence" to "2030-01", "sectorId" to sector)), 200)
        val before = jdbc.queryForMap("SELECT * FROM compliance_indicators WHERE period_id=?", period)
        val result = data(upload(spreadsheet()))
        assertEquals(before, jdbc.queryForMap("SELECT * FROM compliance_indicators WHERE period_id=?", period))
        assertEquals(0, result["blocks"].filter { it["block"].asString() in setOf("COMPLIANCE", "FALL_RISK", "PRESSURE_INJURY") }.sumOf { it["updated"].asInt() })
        assertEquals(3, result["pending"].count { it["field"].asString() == "source" })
        assertNull(jdbc.queryForObject("SELECT hand_hygiene_adherence FROM compliance_indicators WHERE period_id=?", Double::class.java, period))
    }
    @Test fun `criterio 1 sem coluna chave informa mensagem exata`() {
        val result = upload(spreadsheet { it.getSheet("NOTIFICACOES").getRow(0).getCell(0).setCellValue("OUTRA COLUNA") })
        status(result,400)
        assertEquals("VALIDATION_ERROR",json(result)["error"]["code"].asString())
        assertTrue(json(result)["error"]["details"]["fields"][0]["message"].asString().startsWith(SpreadsheetMessages.NO_SECTOR_COLUMN))
        assertNotNull(result.response.getHeader("X-Request-Id"))
    }
    @Test fun `criterio 2 importa cinco blocos oito metas e auditoria`() {
        val auditsBefore=count("audit_logs")
        val result = data(upload(spreadsheet()))
        assertEquals(5,result["blocks"].size()); assertTrue(result["pending"].isEmpty)
        assertEquals(9,result["blocks"].sumOf { it["created"].asInt() })
        for (table in listOf("compliance_indicators","fall_risk_assessments","pressure_injury_risk_assessments","adverse_events","notification_totals","self_notifications","notifications_by_classification","notifications_by_professional_category","notifications_by_description")) assertEquals(1L,count(table),table)
        assertEquals(95.0,jdbc.queryForObject("SELECT fall_risk_assessment_admission FROM compliance_indicators",Double::class.java))
        assertEquals(97.0,jdbc.queryForObject("SELECT pressure_injury_risk_assessment_admission FROM compliance_indicators",Double::class.java))
        assertEquals(75.0,jdbc.queryForObject("SELECT assessed_on_admission FROM fall_risk_assessments",Double::class.java))
        assertEquals(15.0,jdbc.queryForObject("SELECT moderate_risk FROM pressure_injury_risk_assessments",Double::class.java))
        assertEquals(auditsBefore+10,count("audit_logs"))
        assertTrue(jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE resource='SpreadsheetImport' AND action='UPSERT_BATCH' AND period_year=2030 AND period_month=1",Int::class.java)!!>0)
    }
    @Test fun `criterio 3 reimporta atualizando e reporta todas as pendencias`() {
        data(upload(spreadsheet()))
        val id = jdbc.queryForObject("SELECT id FROM compliance_indicators",UUID::class.java)
        val result = data(upload(spreadsheet(listOf("Ala Fictícia","Grafia Desconhecida")) { it.getSheet("METAS").getRow(1).getCell(1).setCellValue("82") }))
        assertEquals(0,result["blocks"].sumOf { it["created"].asInt() }); assertEquals(9,result["blocks"].sumOf { it["updated"].asInt() })
        assertFalse(result["pending"].isEmpty); assertTrue(result["pending"].any { it["sector"].asString() == "Grafia Desconhecida" })
        assertEquals(id,jdbc.queryForObject("SELECT id FROM compliance_indicators",UUID::class.java))
        assertEquals(82.0,jdbc.queryForObject("SELECT complete_wristband FROM compliance_indicators",Double::class.java))
    }
    @Test fun `criterio 4 tres renomeacoes usam alvos corrigidos`() {
        listOf("2A ONCOHEMATO","2B - CARDIO","UTI ONCOHEMATO").forEach { seedSector(it) }
        val result = data(upload(spreadsheet(listOf("ENFERMARIA 2 A","2B CARDIO","UTI ONCOHEMATOLOGIA")),preview=true))
        assertTrue(result["unrecognized"].isEmpty)
        assertEquals(setOf("2A ONCOHEMATO","2B - CARDIO","UTI ONCOHEMATO"),result["sectors"].toList().map { it["sectorName"].asString() }.toSet())
    }
    @Test fun `criterio 5 todas as 53 grafias resolvem sem descarte silencioso`() {
        val aliases = javaClass.getResourceAsStream("/files/sector-aliases.json")!!.use(mapper::readTree)
        assertEquals(53,aliases.size())
        listOf("1A","1B","1C","2A - GASTRO","2A ONCOHEMATO","2B - CARDIO","2B NEUROCLINICA","2C","3A","3B","4A ONCOHEMATO","4B","4C",
            "CENTRO OBSTÉTRICO","EMERGÊNCIA ADULTO","EMERGÊNCIA PEDIÁTRICA","INTERMEDIÁRIO B","INTERMEDIÁRIO C",
            "UTI CARDIOVASCULAR","UTI GERAL 1","UTI GERAL 2","UTI NEUROLÓGICA","UTI ONCOHEMATO").forEach { seedSector(it) }
        val result = data(upload(spreadsheet(aliases.properties().map { it.key }),preview=true))
        assertTrue(result["unrecognized"].isEmpty)
        assertEquals(53,result["sectors"].sumOf { it["spellings"].size() })
        assertEquals(53,result["summary"]["notificationRows"].asInt())
        assertEquals(0L,count("compliance_indicators"))
    }
    @Test fun `criterio 6 PDF continua no frontend sem rota de servidor`() {
        for (path in listOf("/files/dashboard.pdf","/files/historical-series.pdf"))
            status(mvc.perform(get("/api/v1$path").contextPath("/api/v1").header("Authorization","Bearer $token")).andReturn(),404)
    }
    @Test fun `falha depois dos indicadores reverte registros e auditorias`() {
        val auditBefore=count("audit_logs")
        jdbc.execute("CREATE FUNCTION fail_fictitious_adverse() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION ''falha fictícia''; END'")
        jdbc.execute("CREATE TRIGGER fail_fictitious_adverse BEFORE INSERT ON adverse_events FOR EACH ROW EXECUTE FUNCTION fail_fictitious_adverse()")
        try {
            status(upload(spreadsheet()),500)
            for (table in listOf("compliance_indicators","fall_risk_assessments","pressure_injury_risk_assessments","notification_totals","adverse_events")) assertEquals(0L,count(table),table)
            assertEquals(auditBefore,count("audit_logs"))
        } finally { jdbc.execute("DROP TRIGGER fail_fictitious_adverse ON adverse_events"); jdbc.execute("DROP FUNCTION fail_fictitious_adverse()") }
    }
    @Test fun `preview conta os tres indicadores gravados gravados no setor e periodo selecionados`() {
        val bytes = spreadsheet()
        assertEquals(0, data(upload(bytes, preview = true))["summary"]["existingRecords"].asInt())
        data(upload(bytes))
        val before = count("audit_logs")
        val plan = data(upload(bytes, preview = true))
        // Como no original, o total conta só conformidade, risco de queda e risco de LP.
        assertEquals(3, plan["summary"]["existingRecords"].asInt())
        val existing = plan["sectors"][0]["existing"]
        assertEquals(5, existing["NOTIFICATIONS"].asInt())
        for (block in listOf("COMPLIANCE", "FALL_RISK", "PRESSURE_INJURY", "ADVERSE_EVENTS"))
            assertEquals(1, existing[block].asInt())
        assertEquals(before, count("audit_logs"))
        assertEquals(0, data(upload(bytes, preview = true, month = "2"))["summary"]["existingRecords"].asInt())
    }
    @Test fun `preview mostra totais medias ordenacao e nao escreve`() {
        val before=count("audit_logs"); val bytes=spreadsheet()
        val result = upload(bytes,preview=true); val plan=data(result)
        assertEquals(SpreadsheetMessages.READY,json(result)["message"].asString())
        assertEquals(94.5,plan["summary"]["goalAverage"].asDouble()); assertEquals(5,plan["summary"]["adverseCases"].asInt())
        assertEquals(before,count("audit_logs")); assertEquals(0L,count("compliance_indicators"))
    }
    @Test fun `dados parciais sao sinalizados e bloco incompleto nao apaga valores existentes`() {
        data(upload(spreadsheet()))
        val result = data(upload(spreadsheet { it.getSheet("METAS").getRow(1).getCell(5).setCellValue("-"); it.getSheet("RISCO QUEDA").getRow(1).getCell(5).setCellValue("0") }))
        assertTrue(result["pending"].any { it["field"].asString()=="fallRiskAssessmentAdmission" })
        assertTrue(result["pending"].any { it["field"].asString()=="assessedOnAdmission" })
        assertEquals(95.0,jdbc.queryForObject("SELECT fall_risk_assessment_admission FROM compliance_indicators",Double::class.java))
    }
    @Test fun `FILE_VIEW e CREATE sao independentes e validacao precede permissao`() {
        val fileView=permissions.findByRole(Role.ADMIN).single { it.name == "FILE_VIEW" }; val compliance=permissions.findByRole(Role.ADMIN).single { it.name == "COMPLIANCE_INDICATOR_CREATE" }
        permissions.revoke(Role.ADMIN,fileView.id)
        try {
            status(upload(spreadsheet(),preview=true),403)
            status(upload(spreadsheet { it.getSheet("NOTIFICACOES").getRow(0).getCell(0).setCellValue("OUTRA") },preview=true),400)
            status(upload(spreadsheet()),200)
        } finally { permissions.grant(Role.ADMIN,fileView.id) }
        permissions.revoke(Role.ADMIN,compliance.id)
        try { status(upload(spreadsheet()),403); status(upload(spreadsheet(),preview=true),200) }
        finally { permissions.grant(Role.ADMIN,compliance.id) }
        status(upload("ilegivel".toByteArray()),400); status(upload(spreadsheet(),month=null),400)
        assertEquals("BAD_REQUEST",json(upload("ilegivel".toByteArray()))["error"]["code"].asString())
    }
}
