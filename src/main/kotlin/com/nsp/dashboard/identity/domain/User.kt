package com.nsp.dashboard.identity.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "users")
class User(
    @Id
    val id: UUID,

    @Column(nullable = false, length = 120)
    var name: String,

    /** Sempre normalizado — ver [EmailAddress]. */
    @Column(nullable = false, length = 320, unique = true)
    val email: String,

    @Column(name = "password_hash", nullable = false, length = 100)
    var passwordHash: String,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var role: Role,

    @Column(nullable = false)
    var active: Boolean = true,

    @Column(name = "profile_image_url", length = 2048)
    var profileImageUrl: String? = null,

    @Column(name = "created_by")
    val createdBy: UUID? = null,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,

    /** Último login ou renovação da sessão; não mexe em updatedAt, que é a última edição do cadastro. */
    @Column(name = "last_access_at")
    var lastAccessAt: Instant? = null,
) {
    fun rename(newName: String, now: Instant) {
        name = newName.trim()
        updatedAt = now
    }

    fun changeRole(newRole: Role, now: Instant) {
        role = newRole
        updatedAt = now
    }

    fun changeActive(newActive: Boolean, now: Instant) {
        active = newActive
        updatedAt = now
    }

    /** `DELETE /users/{id}` é soft: o usuário continua listado, inativo, e não autentica. */
    fun deactivate(now: Instant) = changeActive(false, now)

    fun changePasswordHash(newHash: String, now: Instant) {
        passwordHash = newHash
        updatedAt = now
    }

    companion object {
        fun create(
            name: String,
            email: String,
            passwordHash: String,
            role: Role,
            createdBy: UUID?,
            now: Instant,
        ): User = User(
            id = UUID.randomUUID(),
            name = name.trim(),
            email = EmailAddress.normalize(email),
            passwordHash = passwordHash,
            role = role,
            active = true,
            createdBy = createdBy,
            createdAt = now,
            updatedAt = now,
        )
    }
}
