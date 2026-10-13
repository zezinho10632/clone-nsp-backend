package com.nsp.dashboard.identity.domain

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.EmbeddedId
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import java.io.Serializable
import java.util.UUID

/** Vínculo N:N entre papel e permissão. Concedido e revogado item a item. */
@Entity
@Table(name = "role_permissions")
class RolePermission(
    @EmbeddedId
    val id: RolePermissionId,
)

@Embeddable
data class RolePermissionId(
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    val role: Role,

    @Column(name = "permission_id", nullable = false)
    val permissionId: UUID,
) : Serializable
