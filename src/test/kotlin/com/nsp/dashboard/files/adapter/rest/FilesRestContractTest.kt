package com.nsp.dashboard.files.adapter.rest

import com.nsp.dashboard.files.domain.*
import com.nsp.dashboard.files.usecase.port.SpreadsheetReaderPort
import com.nsp.dashboard.files.usecase.query.*
import com.nsp.dashboard.files.usecase.command.ImportSpreadsheetUseCase
import com.nsp.dashboard.shared.web.GlobalExceptionHandler
import com.nsp.dashboard.shared.web.RequestIdFilter
import io.mockk.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import tools.jackson.module.kotlin.jacksonObjectMapper
import kotlin.test.*

/** Exercita o contrato e o parser de domínio com células fictícias; OOXML real está no aceite. */
class FilesRestContractTest {
    private val reader=mockk<SpreadsheetReaderPort>()
    private val preview=mockk<PreviewSpreadsheetImportQuery>()
    private val importer=mockk<ImportSpreadsheetUseCase>()
    private val mapper=jacksonObjectMapper()
    private lateinit var mvc: MockMvc
    @BeforeEach fun setup() {
        mvc=MockMvcBuilders.standaloneSetup(SpreadsheetImportController(preview,importer))
            .setCustomArgumentResolvers(SpreadsheetUploadResolver(reader))
            .setControllerAdvice(FilesExceptionHandler(),GlobalExceptionHandler()).addFilters<org.springframework.test.web.servlet.setup.StandaloneMockMvcBuilder>(RequestIdFilter()).build()
    }
    private fun cells()=linkedMapOf(
        "NOTIFICACOES" to listOf(listOf("SETOR NOTIFICADOR"),listOf("Ala Fictícia")),
        "METAS" to listOf(listOf("UNIDADE"),listOf("Ala Fictícia","90","90","90","90","90","90","90","90")),
        "EVENTOS ADVERSOS" to listOf(listOf("SETOR"),listOf("Ala Fictícia","5","12")))
    private fun upload(month: String?="1",year: String?="2030",name: String="ficticia.xlsx",content: ByteArray=byteArrayOf(1),blocks: String?=null,path: String="/preview") =
        multipart("/files/spreadsheet-import$path").file(MockMultipartFile("file",name,"application/octet-stream",content)).also {
            month?.let { value -> it.param("month",value) }; year?.let { value -> it.param("year",value) }; blocks?.let { value -> it.param("blocks",value) }
        }
    @Test fun `erros catalogados chegam ao HTTP com envelope de validacao`() {
        val mutations = listOf<Pair<String,(MutableMap<String,List<List<String>>>) -> Unit>>(
            SpreadsheetMessages.NO_SECTOR_COLUMN to { it["NOTIFICACOES"]=listOf(listOf("OUTRA"),listOf("Ala Fictícia")) },
            SpreadsheetMessages.NO_DATA to { it["NOTIFICACOES"]=listOf(listOf("SETOR NOTIFICADOR")); it.remove("METAS"); it["EVENTOS ADVERSOS"]=listOf(listOf("SETOR")) })
        for ((message,mutate) in mutations) {
            val cells=cells(); mutate(cells); every { reader.read(any()) } returns SpreadsheetCells(cells)
            val result=mvc.perform(upload()).andReturn()
            assertEquals(400,result.response.status,result.response.contentAsString)
            val root=mapper.readTree(result.response.contentAsString); val error=root["error"]
            assertFalse(root["success"].asBoolean()); assertEquals("VALIDATION_ERROR",error["code"].asString())
            assertEquals("Erro de validação",error["message"].asString()); assertTrue(error["details"]["fields"][0]["message"].asString().startsWith(message))
            assertEquals("file",error["details"]["fields"][0]["field"].asString())
            assertEquals(result.response.getHeader("X-Request-Id"),error["requestId"].asString())
        }
        verify { preview wasNot Called; importer wasNot Called }
    }
    @Test fun `arquivo ilegivel vazio e campos ausentes retornam BAD_REQUEST sem details`() {
        every { reader.read(any()) } throws SpreadsheetBadRequest()
        val requests=listOf(upload(),upload(month=null),upload(year=null),upload(month="texto"),upload(content=byteArrayOf()))
        requests.forEach { request ->
            val result=mvc.perform(request).andReturn(); assertEquals(400,result.response.status,result.response.contentAsString)
            val error=mapper.readTree(result.response.contentAsString)["error"]
            assertEquals("BAD_REQUEST",error["code"].asString()); assertTrue(error["details"].isNull)
        }
        verify { preview wasNot Called; importer wasNot Called }
    }
    @Test fun `blocks e traduzido sem caixa e sem espacos e nome desconhecido e recusado antes de ler`() {
        every { reader.read(any()) } returns SpreadsheetCells(cells())
        every { preview.execute(any()) } returns SpreadsheetPreview(1,2030,emptyList(),emptyList(),emptyList(),
            ImportSummary(0,0,0,0,0,0,emptyMap(),null,0),emptyMap(),emptyMap(),available=listOf(SpreadsheetBlock.NOTIFICATIONS,SpreadsheetBlock.COMPLIANCE,SpreadsheetBlock.ADVERSE_EVENTS),
            selected=listOf(SpreadsheetBlock.NOTIFICATIONS,SpreadsheetBlock.ADVERSE_EVENTS))
        val ok=mvc.perform(upload(blocks=" notifications , Adverse_Events ,")).andReturn(); assertEquals(200,ok.response.status,ok.response.contentAsString)
        val data=mapper.readTree(ok.response.contentAsString)["data"]
        assertEquals(listOf("NOTIFICATIONS","COMPLIANCE","ADVERSE_EVENTS"),data["availableBlocks"].toList().map { it.asString() })
        assertEquals(listOf("NOTIFICATIONS","ADVERSE_EVENTS"),data["selectedBlocks"].toList().map { it.asString() })
        verify { preview.execute(match { it.blocks==setOf(SpreadsheetBlock.NOTIFICATIONS,SpreadsheetBlock.ADVERSE_EVENTS) }) }
        mvc.perform(upload(blocks=" ")).andReturn()
        verify { preview.execute(match { it.blocks==null }) }
        clearMocks(reader,preview,answers=false)
        for (path in listOf("/preview","")) {
            val bad=mvc.perform(upload(blocks="NOTIFICATIONS,METAS",path=path)).andReturn(); assertEquals(400,bad.response.status,bad.response.contentAsString)
            val field=mapper.readTree(bad.response.contentAsString)["error"]["details"]["fields"][0]
            assertEquals("VALIDATION_ERROR",mapper.readTree(bad.response.contentAsString)["error"]["code"].asString())
            assertEquals("blocks",field["field"].asString()); assertTrue(field["message"].asString().startsWith("${SpreadsheetMessages.UNKNOWN_BLOCK} METAS"))
        }
        verify { reader wasNot Called; preview wasNot Called; importer wasNot Called }
    }
    @Test fun `aba com lixo nao escolhida nao impede e escolhida ou sem escolha da o erro dela com block e disponiveis`() {
        val dirty=cells(); dirty["METAS"]=listOf(listOf("UNIDADE"),listOf("Ala Fictícia","0,91","abc"))
        every { reader.read(any()) } returns SpreadsheetCells(dirty)
        val problem=SpreadsheetBlockProblem(SpreadsheetBlock.COMPLIANCE,"METAS, linha 2, coluna C","x",  "BAD_NUMBER")
        every { preview.execute(any()) } returns SpreadsheetPreview(1,2030,emptyList(),emptyList(),emptyList(),
            ImportSummary(0,0,0,0,0,0,emptyMap(),null,0),emptyMap(),emptyMap(),problems=listOf(problem))
        val ok=mvc.perform(upload(blocks="NOTIFICATIONS,ADVERSE_EVENTS")).andReturn(); assertEquals(200,ok.response.status,ok.response.contentAsString)
        verify { preview.execute(match { it.blocks==setOf(SpreadsheetBlock.NOTIFICATIONS,SpreadsheetBlock.ADVERSE_EVENTS) && it.spreadsheet.problems.single().block==SpreadsheetBlock.COMPLIANCE }) }
        val listed=mapper.readTree(ok.response.contentAsString)["data"]["blockProblems"][0]
        assertEquals(listOf("block","field","message","kind"),listed.properties().map { it.key })
        assertEquals("COMPLIANCE",listed["block"].asString()); assertEquals("BAD_NUMBER",listed["kind"].asString())
        clearMocks(preview,answers=false)
        for (blocks in listOf(null,"COMPLIANCE")) for (path in listOf("/preview","")) {
            val bad=mvc.perform(upload(blocks=blocks,path=path)).andReturn(); assertEquals(400,bad.response.status,bad.response.contentAsString)
            val field=mapper.readTree(bad.response.contentAsString)["error"]["details"]["fields"][0]
            assertEquals(listOf("field","message","kind","block","availableBlocks"),field.properties().map { it.key })
            assertEquals("METAS, linha 2, coluna C",field["field"].asString()); assertEquals("BAD_NUMBER",field["kind"].asString())
            assertTrue(field["message"].asString().contains("abc")); assertEquals("COMPLIANCE",field["block"].asString())
            assertEquals(listOf("NOTIFICATIONS","COMPLIANCE","ADVERSE_EVENTS"),field["availableBlocks"].toList().map { it.asString() })
        }
        verify { preview wasNot Called; importer wasNot Called }
    }
    @Test fun `limites de data e extensao validam antes de ler arquivo`() {
        for (request in listOf(upload(month="0"),upload(month="13"),upload(year="1999"),upload(year="2101"),upload(name="ficticia.xls"))) {
            val result=mvc.perform(request).andReturn(); assertEquals(400,result.response.status)
            assertEquals("VALIDATION_ERROR",mapper.readTree(result.response.contentAsString)["error"]["code"].asString())
        }
        verify { reader wasNot Called; preview wasNot Called; importer wasNot Called }
    }
    @Test fun `preview expoe contagem existente por bloco e total sem remover campos`() {
        val sector = java.util.UUID.randomUUID()
        val period = java.util.UUID.randomUUID()
        val counts = SpreadsheetBlock.entries.associateWith { if (it == SpreadsheetBlock.NOTIFICATIONS) 5 else 1 }
        every { reader.read(any()) } returns SpreadsheetCells(cells())
        every { preview.execute(any()) } returns SpreadsheetPreview(1, 2030,
            listOf(ImportSector(sector, "Ala Fictícia", listOf("Ala Fictícia"), period, 0, emptyMap(), emptyMap(), counts)),
            emptyList(), emptyList(), ImportSummary(1, 1, 1, 1, 5, 12, emptyMap(), null, 9), emptyMap(), emptyMap())
        val result = mvc.perform(upload()).andReturn()
        assertEquals(200, result.response.status, result.response.contentAsString)
        val data = mapper.readTree(result.response.contentAsString)["data"]
        assertEquals(9, data["summary"]["existingRecords"].asInt())
        val unit = data["sectors"][0]
        assertEquals(sector.toString(), unit["sectorId"].asString())
        assertEquals(period.toString(), unit["periodId"].asString())
        assertEquals(5, unit["existing"]["NOTIFICATIONS"].asInt())
        assertEquals(9, unit["existing"].properties().sumOf { it.value.asInt() })
        assertNotNull(unit["blocks"]); assertNotNull(unit["missing"])
        verify { importer wasNot Called }
    }
    @Test fun `preview traduz resultado em schemas proprios com ordem e mensagem pronta`() {
        every { reader.read(any()) } returns SpreadsheetCells(cells())
        every { preview.execute(any()) } returns SpreadsheetPreview(1,2030,emptyList(),emptyList(),emptyList(),
            ImportSummary(0,0,1,1,5,12,mapOf("completeWristband" to 90.0),90.0,0),emptyMap(),emptyMap())
        val result=mvc.perform(upload()).andReturn(); assertEquals(200,result.response.status,result.response.contentAsString)
        val root=mapper.readTree(result.response.contentAsString)
        assertEquals(listOf("data","message","success"),root.properties().map { it.key })
        assertEquals(listOf("month","year","sectors","unrecognized","pending","summary","warnings","availableBlocks","selectedBlocks","blockProblems"),root["data"].properties().map { it.key })
        assertEquals(SpreadsheetMessages.READY,root["message"].asString())
        verify(exactly=1) { reader.read(any()); preview.execute(match { it.spreadsheet.rows.size==3 && it.month==1 && it.year==2030 }) }
        verify { importer wasNot Called }
    }
}
