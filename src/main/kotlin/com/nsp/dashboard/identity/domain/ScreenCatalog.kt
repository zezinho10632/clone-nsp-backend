package com.nsp.dashboard.identity.domain

import com.nsp.dashboard.shared.domain.ValidationException

data class AccessScreen(val key: String, val name: String, val system: String, val permissions: Set<String>, val adminOnly: Boolean = false)

/** Identity owns screens because they compose its existing role permissions. */
object ScreenCatalog {
    val screens: List<AccessScreen> = listOf(
        AccessScreen("parto-central", "Central", "Parto Seguro", setOf("BIRTH_CENTRAL_VIEW", "BIRTH_CHECKLIST")),
        AccessScreen("parto-lancamentos", "Checklist e lançamentos", "Parto Seguro", setOf("BIRTH_CHECKLIST")),
        AccessScreen("parto-apagar-mes", "Apagar mês", "Parto Seguro", setOf("BIRTH_MONTH_DELETE"), true),
        AccessScreen("cirurgia-central", "Central", "Cirurgia Segura", setOf("SURGERY_CENTRAL_VIEW", "SURGERY_CHECKLIST")),
        AccessScreen("cirurgia-lancamentos", "Checklist e lançamentos", "Cirurgia Segura", setOf("SURGERY_CHECKLIST")),
        // Apagar mês pela tela (V36): só o administrador; o botão fica na Central.
        AccessScreen("cirurgia-apagar-mes", "Apagar mês", "Cirurgia Segura", setOf("SURGERY_MONTH_DELETE"), true),
        AccessScreen("dashboard", "Dashboard e Relatório IA", "Dashboard", setOf("DASHBOARD_VIEW", "NOTIFICATION_GROWTH_RATE_VIEW", "PERIOD_VIEW", "REPORT_VIEW", "SECTOR_VIEW"), false),
        AccessScreen("serie-historica", "Série Histórica", "Dashboard", setOf("HISTORICAL_SERIES_VIEW", "NOTIFICATION_GROWTH_RATE_VIEW", "PERIOD_VIEW", "REPORT_VIEW", "SECTOR_VIEW"), false),
        AccessScreen("cadastros", "Cadastros Gerais", "Dashboard", setOf("CLASSIFICATION_CREATE", "CLASSIFICATION_DELETE", "CLASSIFICATION_UPDATE", "CLASSIFICATION_VIEW", "PERIOD_BATCH", "PERIOD_PATCH", "PERIOD_VIEW", "PROFESSIONAL_CATEGORY_CREATE", "PROFESSIONAL_CATEGORY_DELETE", "PROFESSIONAL_CATEGORY_UPDATE", "PROFESSIONAL_CATEGORY_VIEW", "SECTOR_CREATE", "SECTOR_UPDATE", "SECTOR_VIEW"), false),
        AccessScreen("indicadores", "Indicadores", "Dashboard", setOf("COMPLIANCE_INDICATOR_CREATE", "COMPLIANCE_INDICATOR_UPDATE", "COMPLIANCE_INDICATOR_VIEW", "FALL_RISK_INDICATOR_CREATE", "FALL_RISK_INDICATOR_UPDATE", "FALL_RISK_INDICATOR_VIEW", "PERIOD_VIEW", "PRESSURE_INJURY_INDICATOR_CREATE", "PRESSURE_INJURY_INDICATOR_UPDATE", "PRESSURE_INJURY_INDICATOR_VIEW", "REPORT_VIEW", "SECTOR_VIEW"), false),
        AccessScreen("notificacoes", "Notificações", "Dashboard", setOf("ADVERSE_EVENT_CREATE", "ADVERSE_EVENT_UPDATE", "ADVERSE_EVENT_VIEW", "CLASSIFICATION_VIEW", "NOTIFICATION_BY_CLASSIFICATION_CREATE", "NOTIFICATION_BY_CLASSIFICATION_DELETE", "NOTIFICATION_BY_CLASSIFICATION_UPDATE", "NOTIFICATION_BY_CLASSIFICATION_VIEW", "NOTIFICATION_BY_DESCRIPTION_CREATE", "NOTIFICATION_BY_DESCRIPTION_DELETE", "NOTIFICATION_BY_DESCRIPTION_UPDATE", "NOTIFICATION_BY_DESCRIPTION_VIEW", "NOTIFICATION_BY_PROFESSIONAL_CATEGORY_CREATE", "NOTIFICATION_BY_PROFESSIONAL_CATEGORY_DELETE", "NOTIFICATION_BY_PROFESSIONAL_CATEGORY_UPDATE", "NOTIFICATION_BY_PROFESSIONAL_CATEGORY_VIEW", "NOTIFICATION_GROWTH_RATE_CREATE", "NOTIFICATION_GROWTH_RATE_UPDATE", "NOTIFICATION_GROWTH_RATE_VIEW", "NOTIFICATION_TOTAL_CREATE", "NOTIFICATION_TOTAL_UPDATE", "NOTIFICATION_TOTAL_VIEW", "PERIOD_VIEW", "PROFESSIONAL_CATEGORY_VIEW", "REPORT_VIEW", "SECTOR_VIEW", "SELF_NOTIFICATION_CREATE", "SELF_NOTIFICATION_UPDATE", "SELF_NOTIFICATION_VIEW"), false),
        AccessScreen("changelog", "Changelog", "Dashboard", setOf(), false),
        AccessScreen("carregar-planilha", "Carregar planilha", "Dashboard", setOf("ADVERSE_EVENT_CREATE", "CLASSIFICATION_VIEW", "COMPLIANCE_INDICATOR_CREATE", "FALL_RISK_INDICATOR_CREATE", "FILE_VIEW", "NOTIFICATION_BY_CLASSIFICATION_CREATE", "NOTIFICATION_BY_DESCRIPTION_CREATE", "NOTIFICATION_BY_PROFESSIONAL_CATEGORY_CREATE", "NOTIFICATION_TOTAL_CREATE", "PERIOD_VIEW", "PRESSURE_INJURY_INDICATOR_CREATE", "PROFESSIONAL_CATEGORY_VIEW", "SECTOR_VIEW", "SELF_NOTIFICATION_CREATE", "SPREADSHEET_IMPORT"), false),
        AccessScreen("auditoria", "Auditoria", "Dashboard", setOf("AUDIT_LOG_VIEW"), false),
        AccessScreen("raio-x", "Raio-X", "Dashboard", setOf("PERIOD_VIEW", "SECTOR_VIEW", "XRAY_MANAGE"), false),
        AccessScreen("usuarios", "Usuários e permissões", "Dashboard", setOf("PERMISSION_VIEW", "ROLE_PERMISSION_DELETE", "ROLE_PERMISSION_UPDATE", "ROLE_PERMISSION_VIEW", "ROLE_VIEW", "USER_CREATE", "USER_DELETE", "USER_UPDATE", "USER_VIEW"), true),
        // Metas do Dashboard (V41, Q1 do Douglas): só o administrador.
        AccessScreen("metas-dashboard", "Metas do Dashboard", "Dashboard", setOf("DASHBOARD_GOALS_MANAGE"), true),
        AccessScreen("acessos", "Acessos", "Dashboard", setOf("ACCESS_MANAGE"), true),
        // Pedidos que o chat do assistente mandou ao NSP (V38): só o administrador lista e resolve.
        AccessScreen("pedidos-nsp", "Pedidos ao NSP", "Dashboard", setOf("ASSISTANT_REQUEST_MANAGE"), true),
        AccessScreen("monitoramento-painel", "Painel", "Monitoramento", setOf("MONITORING_ENTRY_CREATE", "MONITORING_ENTRY_DELETE", "MONITORING_ENTRY_UPDATE", "MONITORING_PANEL_VIEW", "SECTOR_VIEW"), false),
        AccessScreen("monitoramento-painel-leitura", "Painel (somente leitura)", "Monitoramento", setOf("MONITORING_PANEL_VIEW"), false),
        AccessScreen("campos-metas", "Campos das metas", "Monitoramento", setOf("MONITORING_FIELDS_MANAGE"), false),
        AccessScreen("distribuicao", "Distribuição", "Monitoramento", setOf("MONITORING_DISTRIBUTION_MANAGE", "PERIOD_VIEW", "SECTOR_VIEW", "USER_VIEW"), false),
        AccessScreen("meu-monitoramento", "Meu monitoramento", "Monitoramento", setOf("MONITORING_ENTRY_CREATE", "MONITORING_ENTRY_DELETE", "MONITORING_ENTRY_UPDATE", "MONITORING_SEND"), false)
    )
    fun require(key: String): AccessScreen = screens.find { it.key == key }
        ?: throw ValidationException("screen", "Tela desconhecida: $key")
}
