package com.nsp.dashboard.identity.adapter.persistence

import com.nsp.dashboard.identity.domain.Permission
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.domain.RolePermission
import com.nsp.dashboard.identity.domain.RolePermissionId
import com.nsp.dashboard.identity.usecase.port.PermissionRepositoryPort
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.findByIdOrNull
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Component
import java.util.UUID

interface PermissionJpaRepository : JpaRepository<Permission, UUID> {

    @Query(
        """
        select p from Permission p
        where p.id in (select rp.id.permissionId from RolePermission rp where rp.id.role = :role)
        order by p.sortOrder
        """,
    )
    fun findByRole(@Param("role") role: Role): List<Permission>

    @Query(
        """
        select p.name from Permission p
        where p.active = true
          and p.id in (select rp.id.permissionId from RolePermission rp where rp.id.role = :role)
        """,
    )
    fun findNamesByRole(@Param("role") role: Role): List<String>
}

interface RolePermissionJpaRepository : JpaRepository<RolePermission, RolePermissionId>

@Component
class PermissionPersistenceAdapter(
    private val permissions: PermissionJpaRepository,
    private val rolePermissions: RolePermissionJpaRepository,
) : PermissionRepositoryPort {

    override fun findById(id: UUID): Permission? = permissions.findByIdOrNull(id)

    override fun findAll(pageable: Pageable): Page<Permission> = permissions.findAll(pageable)

    override fun findByRole(role: Role): List<Permission> = permissions.findByRole(role)

    override fun findNamesByRole(role: Role): Set<String> = permissions.findNamesByRole(role).toSet()

    override fun grant(role: Role, permissionId: UUID) {
        val id = RolePermissionId(role, permissionId)
        if (!rolePermissions.existsById(id)) rolePermissions.save(RolePermission(id))
    }

    override fun revoke(role: Role, permissionId: UUID) {
        rolePermissions.deleteById(RolePermissionId(role, permissionId))
    }
}
