package com.nsp.dashboard.identity.domain

/** Papéis do sistema. Enum fechado com administração, gestão e monitoramento. */
enum class Role(val label: String) {
    ADMIN("Administrador"),
    MANAGER("Gestor"),
    COLLABORATOR("Colaborador de monitoramento"),
}
