package com.nsp.dashboard.xray

import com.nsp.dashboard.audit.domain.*
import com.nsp.dashboard.audit.usecase.command.*
import com.nsp.dashboard.audit.usecase.port.AuditLogRepositoryPort
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.*
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.xray.adapter.ai.XrayReadingJsonAdapter
import com.nsp.dashboard.xray.domain.*
import com.nsp.dashboard.xray.usecase.authorization.XrayAccessPolicy
import com.nsp.dashboard.xray.usecase.command.*
import com.nsp.dashboard.xray.usecase.port.*
import com.nsp.dashboard.xray.usecase.query.*
import io.mockk.*
import org.junit.jupiter.api.Test
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

class XrayUseCaseTest {
    private val repo = FakeXrayRepository()
    private val clock = Clock.fixed(Instant.parse("2030-07-01T12:00:00Z"),ZoneOffset.UTC)
    private var user = AuthenticatedUser(UUID.randomUUID(),"autor@exemplo.test","Autor Fictício",Role.ADMIN,setOf("AUDIT_LOG_VIEW","XRAY_MANAGE"))
    private val current = object : CurrentUserProvider { override fun require() = user; override fun find() = user }
    private val access = XrayAccessPolicy(current)
    private val auditRepo = mockk<AuditLogRepositoryPort>()
    private val audits = mutableListOf<AuditLog>()
    private val audit = RegisterAuditEntryUseCase(auditRepo,current,clock)
    private val get = GetXrayRunQuery(repo,access)
    private val mapper = JsonMapper.builder().addModule(KotlinModule.Builder().build()).build()
    private val codec = XrayReadingJsonAdapter(mapper)
    private val sector = UUID.randomUUID().toString()
    private var data = XrayData(listOf(XraySector(sector,"UNIDADE TESTE A")), compliance = listOf(row(1,50.0),row(2,75.0)))
    private fun row(m: Int, value: Double) = XrayRow(sector,2030,m,XrayNumbers.indicators.associate { it.first to value })
    private val create = CreateXrayRunUseCase(repo,XrayDataPort { data },access,audit,get,clock)
    init { every { auditRepo.append(any()) } answers { firstArg<AuditLog>().also { audits += it } } }
    private fun run() = create.execute(CreateXrayRunInput(2030,1,2))
    private fun reader(outcome: XrayNarration, limit: Int = 12) = WriteXrayReadingUseCase(repo,access,get,XrayNarratorPort { outcome },codec,audit,clock,limit)
    private fun mutations() = listOf(repo.runs.toMap(),repo.tracks.toMap(),repo.events.toList(),audits.toList())

    @Test fun `resolvido reaparece reabre com evento autor sistema e recorrencia`() {
        val first = run(); val f = first.findings.first { it.occurrence.finding.code=="SEM_DADOS" }
        val treat = TreatXrayFindingUseCase(repo,access,audit,clock)
        treat.execute(f.occurrence.id,TreatXrayFindingInput("resolvido","Conferido na origem"))
        val second=run(); val again=second.findings.single { it.occurrence.finding.fp==f.occurrence.finding.fp }
        assertTrue(again.occurrence.reopened); assertTrue(again.recurrent); assertFalse(again.isNew)
        assertEquals("aberto",again.track!!.status); assertEquals(2,again.track.seen)
        assertEquals("Sistema (Raio-X)",again.track.updatedBy)
        assertEquals("Reaberto: o achado voltou a aparecer na nova execução.",again.track.note)
        val event=second.events.single { it.fp==f.occurrence.finding.fp }
        assertEquals("reabertura",event.kind); assertEquals("resolvido",event.statusFrom); assertEquals("aberto",event.statusTo)
        assertEquals(first.run.id,second.previous!!.id)
        assertEquals(2,GetXrayFindingQuery(repo,access).execute(f.occurrence.id).occurrences.size)
        assertTrue(get.execute(first.run.id).findings.single { it.occurrence.id==f.occurrence.id }.track!!.status=="aberto")
        assertEquals(listOf(AuditAction.XRAY_RUN,AuditAction.XRAY_FINDING,AuditAction.XRAY_RUN),audits.map { it.action })
    }
    @Test fun `positivo nasce resolvido e nao reabre`() {
        val first=run(); val positive=first.findings.first { it.occurrence.finding.severity=="positivo" }
        assertEquals("resolvido",positive.track!!.status)
        assertTrue(positive.isNew)
        val second=run().findings.single { it.occurrence.finding.fp==positive.occurrence.finding.fp }
        assertFalse(second.occurrence.reopened); assertEquals("resolvido",second.track!!.status)
    }
    @Test fun `gone compara somente mesmo escopo exclui positivos e nao resolve track`() {
        val first=run(); data=data.copy(compliance=emptyList())
        val second=run()
        assertEquals(first.findings.filter { it.occurrence.finding.severity!="positivo" }.map { it.occurrence.finding.fp }.toSet(),second.gone.map { it.finding.fp }.toSet())
        assertTrue(repo.tracks.values.any { it.status=="aberto" })
        val other=create.execute(CreateXrayRunInput(2030,1,1)); assertNull(other.previous); assertTrue(other.gone.isEmpty())
        data=data.copy(compliance=listOf(row(1,50.0),row(2,75.0)))
        val returned=run(); assertTrue(returned.findings.none { it.recurrent }); assertTrue(returned.findings.none { it.isNew })
    }
    @Test fun `tratamento exige situacao valida e nota de cinco a mil caracteres`() {
        val id=run().findings.first().occurrence.id; val before=mutations()
        val treat=TreatXrayFindingUseCase(repo,access,audit,clock)
        for(input in listOf(TreatXrayFindingInput("aberto",null),TreatXrayFindingInput("aberto","  oi  "),TreatXrayFindingInput("aberto","a".repeat(1001)),TreatXrayFindingInput("outro","Conferido"))) assertFailsWith<XrayBadRequest> { treat.execute(id,input) }
        assertEquals(before,mutations())
        assertEquals("Conferido",treat.execute(id,TreatXrayFindingInput("justificado","  Conferido  ")).note)
        assertEquals("Autor Fictício",audits.last().userName)
    }
    @Test fun `IA desligada cota erro ou JSON invalido nao grava nada`() {
        val id=run().run.id; val before=mutations()
        for(outcome in listOf(XrayNarration.Disabled,XrayNarration.RateLimited,XrayNarration.Failed)) assertFailsWith<XrayAiUnavailable> { reader(outcome).execute(id,"ia") }
        for(text in listOf("{}","[]","{\"resumo\":123,\"leituras\":[],\"prioridades\":[]}","{\"resumo\":\"ok\",\"leituras\":[],\"prioridades\":[]} {}")) assertFailsWith<XrayAiInvalid> { reader(XrayNarration.Written(text,"modelo-ficticio")).execute(id,"ia") }
        assertEquals(before,mutations())
    }
    @Test fun `leitura por IA aceita bloco json guarda fonte modelo e autoria sem texto do cliente`() {
        val id=run().run.id
        val json="```json\n{\"resumo\":\"Leitura fictícia\",\"leituras\":[{\"tema\":\"Tema\",\"mostra\":\"Mostra\",\"hipoteses\":[],\"faltam\":[]}],\"prioridades\":[]}\n```"
        val r=reader(XrayNarration.Written(json,"modelo-ficticio")).execute(id,"ia")
        assertEquals("ia",r.run.narrativeSource); assertEquals("modelo-ficticio",r.run.narrativeModel); assertEquals("Autor Fictício",r.run.narrativeBy)
        assertEquals("Leitura fictícia",r.run.narrative.resumo); assertEquals("leitura",r.events.first().kind)
        assertEquals(AuditAction.XRAY_READING,audits.last().action)
        val rules=reader(XrayNarration.Disabled).execute(id,"regras")
        assertEquals(XrayRuleReading.read(rules.run.analysis,rules.run.scopeLabel),rules.run.narrative)
        assertNull(rules.run.narrativeModel)
    }
    @Test fun `cota de usuario nao grava quando estoura`() {
        val id=run().run.id
        val r=reader(XrayNarration.Written("{\"resumo\":\"ok\",\"leituras\":[],\"prioridades\":[]}","ficticio"),1)
        r.execute(id,"ia"); val before=mutations()
        assertFailsWith<XrayAiUnavailable> { r.execute(id,"ia") }; assertEquals(before,mutations())
    }
    @Test fun `relatorio valida nome registra paginas e audita`() {
        val id=run().run.id; val reports=RegisterXrayReportUseCase(repo,access,audit,clock)
        assertFailsWith<XrayBadRequest> { reports.execute(id,RegisterXrayReportInput(null,2)) }
        reports.execute(id,RegisterXrayReportInput("teste.pdf",3))
        assertEquals("teste.pdf · 3 páginas",repo.events.last().detail); assertEquals(AuditAction.XRAY_REPORT,audits.last().action)
    }
    @Test fun `meses ausentes nulos ou zero usam janeiro a dezembro como no motor`() {
        for(input in listOf(CreateXrayRunInput(2030),CreateXrayRunInput(2030,0,0))) {
            val scope=create.execute(input).run.analysis.scope
            assertEquals(1,scope.from); assertEquals(12,scope.to)
        }
    }
    @Test fun `erros de escopo recursos ausentes e nao administrador precedem dados`() {
        for(input in listOf(CreateXrayRunInput(null),CreateXrayRunInput(1999),CreateXrayRunInput(2030,5,2),CreateXrayRunInput(2030,-1,1),CreateXrayRunInput(2030,1,2,UUID.randomUUID()))) assertFailsWith<XrayBadRequest> { create.execute(input) }
        assertFailsWith<XrayMissing> { get.execute(UUID.randomUUID()) }
        assertFailsWith<XrayMissing> { GetXrayFindingQuery(repo,access).execute(UUID.randomUUID()) }
        for(role in listOf(Role.MANAGER,Role.COLLABORATOR)) {
            user=user.copy(role=role, permissions=emptySet())
            assertFailsWith<AccessDeniedException> { get.execute(UUID.randomUUID()) }
            assertFailsWith<AccessDeniedException> { run() }
        }
        assertTrue(repo.runs.isEmpty())
    }
}
