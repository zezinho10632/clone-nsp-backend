package com.nsp.dashboard.migration

import com.nsp.dashboard.migration.adapter.source.JsonMigrationSource
import com.nsp.dashboard.migration.domain.MigrationRules
import com.nsp.dashboard.files.usecase.port.SectorAliasesPort
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import tools.jackson.databind.json.JsonMapper
import java.nio.file.Path
import kotlin.test.*

class MigrationSourceTest {
    @Test fun `mini acervo e completo e sem duplicar agregados`() {
        val aliases = mockk<SectorAliasesPort>()
        every { aliases.aliases() } returns emptyMap()
        val archive = JsonMigrationSource(JsonMapper.builder().build(), aliases).read(Path.of("src/test/resources/migration-fixture"))
        MigrationRules.validate(archive)
        assertEquals(2, archive.rows.count { it.table == "sectors" })
        assertEquals(24, archive.rows.count { it.table == "periods" })
        assertEquals(2, archive.rows.count { it.table == "compliance_indicators" })
        assertEquals(2, archive.rows.count { it.generatedId })
        assertEquals(60, archive.permissions.size)
        assertEquals(51, archive.roles["MANAGER"]!!.size)
        assertTrue(archive.ignored.values.sum() > 0)
    }
}
