package com.nsp.dashboard.surgery

import com.nsp.dashboard.organization.domain.PeriodStatus
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.organization.usecase.port.PeriodReference
import com.nsp.dashboard.organization.usecase.port.SectorReference
import com.nsp.dashboard.surgery.adapter.persistence.SurgeryImportPeriodAdapter
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SurgeryImportPeriodAdapterTest {
    private val organization = mockk<OrganizationLookupPort>()
    private val adapter = SurgeryImportPeriodAdapter(organization)
    private val hospital = SectorReference(UUID.randomUUID(), "HOSPITAL DO HOMEM", true)
    private val other = SectorReference(UUID.randomUUID(), "Centro Cirúrgico", true)

    private fun period(sector: SectorReference, month: Int, status: PeriodStatus) =
        PeriodReference(UUID.randomUUID(), sector, month, 2026, status, true)

    init { every { organization.listSectors() } returns listOf(other, hospital) }

    @Test fun `casa o setor pelo nome normalizado e acha o mes fechado`() {
        every { organization.listPeriods(hospital.id, 2026) } returns listOf(period(hospital, 8, PeriodStatus.CLOSED), period(hospital, 9, PeriodStatus.OPEN))
        every { organization.listPeriods(other.id, 2026) } returns listOf(period(other, 9, PeriodStatus.CLOSED))
        assertTrue(adapter.closed("HH", "2026-08", false))
        assertFalse(adapter.closed("HH", "2026-09", false), "mês fechado de outro setor não vale")
        assertTrue(adapter.closed("CC", "2026-09", false))
    }

    @Test fun `periodo inexistente nao e fechado`() {
        every { organization.listPeriods(any<UUID>(), any<Int>()) } returns emptyList()
        assertFalse(adapter.closed("HH", "2026-11", false))
        every { organization.listSectors() } returns emptyList()
        assertFalse(adapter.closed("HH", "2026-08", true))
    }

    @Test fun `sem lock usa o periodo listado e com lock resolve para lancamento`() {
        val listedOpen = period(hospital, 8, PeriodStatus.OPEN)
        every { organization.listPeriods(hospital.id, 2026) } returns listOf(listedOpen)
        every { organization.listPeriods(other.id, 2026) } returns emptyList()
        every { organization.resolvePeriodForLaunch(listedOpen.id) } returns listedOpen.copy(status = PeriodStatus.CLOSED)
        assertFalse(adapter.closed("HH", "2026-08", false))
        verify(exactly = 0) { organization.resolvePeriodForLaunch(any()) }
        assertTrue(adapter.closed("HH", "2026-08", true), "com lock vale o estado travado lido na transação")
        verify(exactly = 1) { organization.resolvePeriodForLaunch(listedOpen.id) }
    }
}
