package com.nsp.dashboard.identity.domain

import com.nsp.dashboard.identity.domain.policy.ScreenAccessPolicy
import org.junit.jupiter.api.Test
import kotlin.test.*

class ScreenAccessPolicyTest {
    @Test fun `liberar uma tela concede exatamente seu pacote`() {
        val screens = ScreenAccessPolicy.screens(Role.MANAGER, emptyMap(), mapOf("raio-x" to true))
        assertEquals(setOf("raio-x"), screens)
        assertEquals(ScreenCatalog.require("raio-x").permissions, ScreenAccessPolicy.permissions(Role.MANAGER, emptySet(), emptyMap(), mapOf("raio-x" to true)))
    }
    @Test fun `bloquear remove so exclusivos e preserva compartilhadas e permissoes fora de pacotes`() {
        val role = ScreenCatalog.screens.flatMap { it.permissions }.toSet() + "CUSTOM_OPERATION"
        val effective = ScreenAccessPolicy.permissions(Role.MANAGER, role, mapOf("dashboard" to true, "serie-historica" to true), mapOf("dashboard" to false))
        assertFalse("DASHBOARD_VIEW" in effective)
        assertTrue("REPORT_VIEW" in effective)
        assertTrue("SECTOR_VIEW" in effective)
        assertTrue("HISTORICAL_SERIES_VIEW" in effective)
        assertTrue("CUSTOM_OPERATION" in effective)
        assertTrue("XRAY_MANAGE" in effective) // não é tela bloqueada para a pessoa: segue o cargo
    }
    @Test fun `admin sempre ve todas as telas e mantem as permissoes do cargo`() {
        val blocked = ScreenCatalog.screens.associate { it.key to false }
        assertEquals(ScreenCatalog.screens.map { it.key }.toSet(), ScreenAccessPolicy.screens(Role.ADMIN, emptyMap(), blocked))
        assertEquals(setOf("FILE_VIEW", "REPORT_VIEW"), ScreenAccessPolicy.permissions(Role.ADMIN, setOf("FILE_VIEW", "REPORT_VIEW"), emptyMap(), blocked))
    }
    @Test fun `colaborador padrao mantem exatamente as quatro permissoes de monitoramento`() {
        val screens = ScreenAccessPolicy.screens(Role.COLLABORATOR, mapOf("meu-monitoramento" to true), emptyMap())
        assertEquals(setOf("meu-monitoramento"), screens)
        assertEquals(setOf("MONITORING_ENTRY_CREATE", "MONITORING_ENTRY_UPDATE", "MONITORING_ENTRY_DELETE", "MONITORING_SEND"),
            ScreenAccessPolicy.permissions(Role.COLLABORATOR, setOf("MONITORING_ENTRY_CREATE", "MONITORING_ENTRY_UPDATE", "MONITORING_ENTRY_DELETE", "MONITORING_SEND"), mapOf("meu-monitoramento" to true), emptyMap()))
    }
    @Test fun `override tem precedencia e telas administrativas nunca sao concedidas`() {
        assertEquals(setOf("raio-x"), ScreenAccessPolicy.screens(Role.COLLABORATOR,
            mapOf("dashboard" to true), mapOf("dashboard" to false, "raio-x" to true, "usuarios" to true, "acessos" to true)))
        assertFailsWith<com.nsp.dashboard.shared.domain.ValidationException> { ScreenCatalog.require("inexistente") }
    }
    @Test fun `sem ajuste por pessoa valem exatamente as permissoes do cargo`() {
        // O editor avançado continua mandando: revogar REPORT_VIEW do cargo vale mesmo com o Dashboard ligado.
        val role = setOf("DASHBOARD_VIEW", "SECTOR_VIEW", "USER_VIEW", "USER_UPDATE")
        assertEquals(role, ScreenAccessPolicy.permissions(Role.MANAGER, role, mapOf("dashboard" to true, "serie-historica" to true), emptyMap()))
    }
    @Test fun `ligar tela no cargo concede o pacote e desligar revoga so o exclusivo`() {
        val (grant, none) = ScreenAccessPolicy.roleSync(setOf("raio-x", "dashboard"), "raio-x", true)
        assertEquals(ScreenCatalog.require("raio-x").permissions, grant); assertTrue(none.isEmpty())
        val (nothing, revoke) = ScreenAccessPolicy.roleSync(setOf("serie-historica"), "dashboard", false)
        assertTrue(nothing.isEmpty())
        assertEquals(setOf("DASHBOARD_VIEW"), revoke)
    }
}
