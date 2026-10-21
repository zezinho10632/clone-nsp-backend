package com.nsp.dashboard.identity.domain.policy

import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.domain.ScreenCatalog

/**
 * Composição pura, na requisição. Sem cache e sem dependência de HTTP ou persistência.
 *
 * O cargo continua sendo a fonte das permissões (o editor avançado de permissões por cargo segue valendo).
 * Ligar/desligar uma tela para o cargo sincroniza as permissões do cargo ([roleSync]); o ajuste por pessoa
 * soma o pacote das telas que ela ganhou e tira só o que é exclusivo das telas bloqueadas para ela.
 */
object ScreenAccessPolicy {
    fun screens(role: Role, inherited: Map<String, Boolean>, overrides: Map<String, Boolean>): Set<String> =
        ScreenCatalog.screens.filter { screen ->
            role == Role.ADMIN || (!screen.adminOnly && (overrides[screen.key] ?: inherited[screen.key] ?: false))
        }.map { it.key }.toSet()

    /**
     * Sem ajuste por pessoa, devolve exatamente as permissões do cargo (o administrador também: o editor
     * avançado continua valendo para ele). Tela liberada para a pessoa soma o pacote dela; tela bloqueada
     * para a pessoa tira só o que nenhuma outra tela liberada usa.
     */
    fun permissions(role: Role, rolePermissions: Set<String>, inherited: Map<String, Boolean>, overrides: Map<String, Boolean>): Set<String> {
        if (role == Role.ADMIN) return rolePermissions
        val screens = screens(role, inherited, overrides)
        val granted = bundle(screens - screens(role, inherited, emptyMap()))
        val removed = bundle(overrides.filterValues { !it }.keys) - bundle(screens)
        return (rolePermissions + granted) - removed
    }

    /**
     * Permissões a conceder e a revogar no cargo quando a tela `screen` é ligada/desligada para ele.
     * Ligar concede o pacote; desligar revoga só o que não é usado por outra tela que o cargo ainda tem.
     */
    fun roleSync(roleScreensAfter: Set<String>, screen: String, allowed: Boolean): Pair<Set<String>, Set<String>> {
        val pack = ScreenCatalog.require(screen).permissions
        return if (allowed) pack to emptySet() else emptySet<String>() to (pack - bundle(roleScreensAfter - screen))
    }

    private fun bundle(keys: Set<String>): Set<String> =
        ScreenCatalog.screens.filter { it.key in keys }.flatMap { it.permissions }.toSet()
}
