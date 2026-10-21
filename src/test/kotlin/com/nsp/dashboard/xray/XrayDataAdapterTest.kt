package com.nsp.dashboard.xray

import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.indicators.usecase.query.IndicatorLaunchReference
import com.nsp.dashboard.monitoring.usecase.query.*
import com.nsp.dashboard.notifications.domain.NotificationKind
import com.nsp.dashboard.notifications.usecase.query.NotificationLaunchReference
import com.nsp.dashboard.organization.domain.PeriodStatus
import com.nsp.dashboard.organization.usecase.port.*
import com.nsp.dashboard.reporting.usecase.query.*
import com.nsp.dashboard.xray.adapter.persistence.XrayDataAdapter
import io.mockk.*
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.*

class XrayDataAdapterTest {
    @Test fun `somente unidades e periodos ativos existencia por linha e descricoes distintas do ano`() {
        val sector=SectorReference(UUID.randomUUID(),"UNIDADE TESTE A",true)
        val inactive=SectorReference(UUID.randomUUID(),"UNIDADE TESTE B",false)
        val p=PeriodReference(UUID.randomUUID(),sector,1,2030,PeriodStatus.OPEN,true)
        val off=p.copy(id=UUID.randomUUID(),month=2,active=false)
        val hidden=p.copy(id=UUID.randomUUID(),sector=inactive)
        val past=p.copy(id=UUID.randomUUID(),year=2029)
        val snapshot=mockk<ReadReportingSnapshotQuery>(); val monitoring=mockk<ReadSentMonitoringComplianceQuery>()
        fun indicator(p: PeriodReference) = IndicatorLaunchReference(UUID.randomUUID(),p.id,p.sector.id,p.month,p.year,
            mapOf("completeWristband" to 81.0,"fallRiskAssessment" to 61.0,"fallRiskAssessmentAdmission" to 96.0,"pressureInjuryRiskAssessment" to 62.0,"pressureInjuryRiskAssessmentAdmission" to 97.0),null,null,null)
        fun description(p: PeriodReference,text: String,qty: Int) = NotificationLaunchReference(UUID.randomUUID(),p.id,p.sector.id,p.month,p.year,mapOf("description" to text,"descriptionQuantity" to qty),null,null,null)
        val descriptions=listOf(description(p,"Teste ação",3),description(p,"TESTE ACAO",4),description(p,"Teste ação",2),description(past,"Texto só no passado",9),description(off,"Texto inativo",1))
        every { snapshot.execute(listOf(2029,2030),null) } returns ReportingSnapshot(listOf(sector,inactive),listOf(p,off,hidden,past),
            mapOf(IndicatorKind.COMPLIANCE to listOf(p,off,hidden).associate { it.id to indicator(it) }),
            mapOf(NotificationKind.DESCRIPTION to descriptions.groupBy { it.periodId }),mapOf(UUID.randomUUID() to "Classe Fictícia"),emptyMap())
        every { monitoring.execute(2030) } returns listOf(SentMonitoringCompliance("2030-01",sector.id,mapOf("fallRiskAssessmentAdmission" to 99.0,"fallRiskAssessment" to 66.0)))
        val result=XrayDataAdapter(snapshot,monitoring).load(2030)
        assertEquals(listOf(sector.id.toString()),result.sectors.map { it.id })
        val values=result.compliance.single().values
        assertEquals(96.0,values["queda_adm"]); assertEquals(61.0,values["queda_dia"])
        assertEquals(97.0,values["lp_adm"]); assertEquals(62.0,values["lp_dia"])
        assertNull(values["higiene"]); assertTrue(result.fallRisk.isEmpty())
        assertEquals(setOf("Teste ação","TESTE ACAO"),result.names.getValue("description").map { it.name }.toSet())
        assertEquals(4,result.notifItems.size) // inclui ano anterior para diagnóstico; exclui período inativo
        assertEquals(99.0,result.monitorSent.single().compliance["queda_adm"])
        assertEquals(66.0,result.monitorSent.single().compliance["queda_dia"])
        verify(exactly=1) { monitoring.execute(2030) }
    }
}
