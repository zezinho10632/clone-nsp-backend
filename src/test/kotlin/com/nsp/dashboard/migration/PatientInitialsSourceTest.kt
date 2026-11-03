package com.nsp.dashboard.migration

import com.nsp.dashboard.birth.adapter.source.BirthMigrationJson
import com.nsp.dashboard.surgery.adapter.source.SurgeryMigrationJson
import org.junit.jupiter.api.Test
import tools.jackson.module.kotlin.jacksonObjectMapper
import kotlin.test.assertEquals

class PatientInitialsSourceTest {
    @Test fun `LGPD carga historica converte paciente e preserva nomes de colaboradores`() {
        val values = mapOf("id" to "FICTICIO", "competence" to "2026-11", "origin" to "planilha",
            "initials" to "Ágata de Çedro Élios", "answers" to "{}", "details" to "{}", "multi" to "{}",
            "created_by_name" to "Autora Fictícia", "updated_by_name" to "Gestora Fictícia", "responsible" to "Responsável Fictícia")
        val mapper = jacksonObjectMapper()
        val surgery = SurgeryMigrationJson.checklist(values, mapper)
        val birth = BirthMigrationJson.checklist(values, mapper)
        assertEquals("ACE", surgery.initials); assertEquals("ACE", birth.initials)
        assertEquals("Autora Fictícia", surgery.userName); assertEquals("Autora Fictícia", birth.userName)
        assertEquals("Gestora Fictícia", surgery.updatedBy); assertEquals("Gestora Fictícia", birth.updatedBy)
        assertEquals("Responsável Fictícia", birth.responsible)
    }
}
