package com.nsp.dashboard.identity.usecase.port

import com.nsp.dashboard.identity.domain.Permission
import com.nsp.dashboard.identity.domain.Role
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.util.UUID

interface PermissionRepositoryPort {
    fun findById(id: UUID): Permission?

    /** Catálogo na ordem de listagem. */
    fun findAll(pageable: Pageable): Page<Permission>

    /** Permissões concedidas ao papel, na ordem do catálogo. */
    fun findByRole(role: Role): List<Permission>

    /** Só os nomes — é o que a autorização de cada requisição consulta. */
    fun findNamesByRole(role: Role): Set<String>

    /** Concede; não faz nada se já estiver concedida. */
    fun grant(role: Role, permissionId: UUID)

    /** Revoga; não faz nada se não estiver concedida. */
    fun revoke(role: Role, permissionId: UUID)
}
