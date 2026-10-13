package com.nsp.dashboard.migration

import com.nsp.dashboard.migration.domain.*
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.*

class MigrationRulesTest {
    @Test fun `UUID v5 coincide com vetor conhecido e separa chaves naturais`() {
        assertEquals(UUID.fromString("cfbff0d1-9375-5685-968c-48ce8b15ae17"), MigrationRules.deterministicId("example.com"))
        assertEquals(5, MigrationRules.deterministicId("table:period:dimension").version())
        assertEquals(MigrationRules.deterministicId("a"), MigrationRules.deterministicId("a"))
        assertNotEquals(MigrationRules.deterministicId("a"), MigrationRules.deterministicId("b"))
    }
    @Test fun `setor resolve por ID preservado ou alias e falha em orfao`() {
        val id = UUID.randomUUID(); val sectors = mapOf(id to "Unidade Fictícia Atual")
        assertEquals(id, MigrationRules.resolveSector(id, "Nome antigo", sectors, emptyMap()))
        assertEquals(id, MigrationRules.resolveSector(null, "UF antiga", sectors, mapOf("UF antiga" to "Unidade Fictícia Atual")))
        assertFailsWith<IllegalArgumentException> { MigrationRules.resolveSector(UUID.randomUUID(), null, sectors, emptyMap()) }
        assertFailsWith<IllegalStateException> { MigrationRules.resolveSector(null, "não existe", sectors, emptyMap()) }
    }
    @Test fun `zero com ID e lancamento real mas zero agregado e ausencia ambiguos`() {
        assertTrue(MigrationRules.hasData(UUID.randomUUID(), listOf(0, 0)))
        assertTrue(MigrationRules.hasData(null, listOf(0, 5)))
        assertFalse(MigrationRules.hasData(null, listOf(0, null)))
        assertFalse(MigrationRules.hasData(null, emptyList()))
    }
    @Test fun `conciliacao indica rollback e motivos sem declarar commit`() {
        val r = MigrationReport(true)
        r.tables["sectors"] = Reconciliation(3, 1, 1, 1)
        r.notes.add("ausência"); r.divergences.add("FK órfã")
        assertContains(r.render(), "sectors | 3 | 1 | 1 | 1")
        assertContains(r.render(), "committed=false")
        assertContains(r.render(), "DIVERGÊNCIA: FK órfã")
    }
    @Test fun `duplicata e percentual invalido sao rejeitados`() {
        val row = MigrationRow("sectors", mapOf("id" to UUID.randomUUID()), "fictício")
        assertFailsWith<IllegalArgumentException> { MigrationRules.validate(MigrationArchive(listOf(row, row), emptyList(), emptyMap(), emptyMap(), emptySet())) }
        val bad = MigrationRow("compliance_indicators", mapOf("id" to UUID.randomUUID(), "complete_wristband" to 101.0), "fictício")
        assertFailsWith<IllegalArgumentException> { MigrationRules.validate(MigrationArchive(listOf(bad), emptyList(), emptyMap(), emptyMap(), emptySet())) }
    }
}
