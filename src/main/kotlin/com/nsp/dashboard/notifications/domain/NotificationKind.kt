package com.nsp.dashboard.notifications.domain

enum class NotificationKind(val resource: String, val auditLabel: String) {
    TOTAL("NotificationTotal", "notificações totais"),
    CLASSIFICATION("NotificationByClassification", "notificações por classificação"),
    DESCRIPTION("NotificationByDescription", "notificações por descrição"),
    PROFESSIONAL_CATEGORY("NotificationByProfessionalCategory", "notificações por categoria profissional"),
    SELF("SelfNotification", "auto-notificações"),
    ADVERSE("AdverseEvent", "eventos adversos"),
    GROWTH("NotificationGrowthRate", "taxas de crescimento");
}
