package com.nsp.dashboard.identity.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.util.UUID

/** Item do catálogo de permissões, no padrão `RECURSO_ACAO` (60 no total). */
@Entity
@Table(name = "permissions")
class Permission(
    @Id
    val id: UUID,

    @Column(nullable = false, length = 100, unique = true)
    val name: String,

    @Column(nullable = false, length = 255)
    val description: String,

    @Column(nullable = false)
    val active: Boolean = true,

    @Column(name = "sort_order", nullable = false)
    val sortOrder: Int,
)
