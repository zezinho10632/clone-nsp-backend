package com.nsp.dashboard.surgery

import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.shared.spreadsheet.MonthWorkbookWriter
import com.nsp.dashboard.shared.spreadsheet.SheetModel
import com.nsp.dashboard.surgery.domain.*
import com.nsp.dashboard.surgery.usecase.authorization.SurgeryAccessPolicy
import com.nsp.dashboard.surgery.usecase.command.ExportSurgeryMonthUseCase
import com.nsp.dashboard.surgery.usecase.port.SurgeryRepositoryPort
import io.mockk.*
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.*

/** A exportação só escreve "NÃO PREENCHIDO" onde a regra de conta também o conta (decisão A, 14/12/2026). */
class SurgeryExportTest {
    private val admin = AuthenticatedUser(UUID.randomUUID(),"ficticia@exemplo.test","Pessoa Fictícia",Role.ADMIN,setOf("SURGERY_CENTRAL_VIEW"))
    private val current = mockk<CurrentUserProvider> { every { require() } returns admin }
    private val repository = mockk<SurgeryRepositoryPort>()
    private val writer = mockk<MonthWorkbookWriter>()
    private val export = ExportSurgeryMonthUseCase(repository,SurgeryAccessPolicy(current),writer,mockk<RegisterAuditEntryUseCase>(relaxed = true))

    private fun cells(row: SurgeryChecklist, competence: String = row.competence): Map<String,Any?> {
        every { repository.list() } returns listOf(row)
        var model: SheetModel? = null
        every { writer.write(any()) } answers { model = firstArg<List<SheetModel>>().single(); ByteArray(0) }
        export.execute(competence)
        return model!!.let { m -> m.columns.map { it.label }.zip(m.rows.single()).toMap() }
    }
    private fun label(key: String) = SurgeryCatalog.questions.first { it.key == key }.label

    @Test fun `Forms 2026-11 escreve NAO PREENCHIDO so nas perguntas do Forms`() {
        val row = cells(SurgeryChecklist("Pabc","2026-11","planilha","HH","1B",answers = mapOf("nome" to "SIM")))
        assertEquals("NÃO PREENCHIDO",row[label("termo_cir")])
        assertNull(row[label("acesso")]); assertNull(row[label("opme")])
    }
    @Test fun `tela 2026-11 escreve NAO PREENCHIDO tambem em acesso e OPME`() {
        val row = cells(SurgeryChecklist("Tabc","2026-11","sistema","HH","1B"))
        assertEquals("NÃO PREENCHIDO",row[label("acesso")]); assertEquals("NÃO PREENCHIDO",row[label("opme")])
        assertNull(row[label("alergia")])   // perfil: vazio continua vazio
        assertEquals("não se aplica (condicional)",row[label("vad_equip")])
    }
    @Test fun `ate 2026-10 a exportacao nao escreve NAO PREENCHIDO`() {
        for (origin in listOf("sistema","planilha")) {
            val row = cells(SurgeryChecklist("Pabc","2026-10",origin,"HH","1B"))
            assertTrue(SurgeryCatalog.questions.filter { it.whenCondition == null }.all { row[it.label] == null }, origin)
        }
    }
}
