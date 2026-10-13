package com.nsp.dashboard.identity.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.EmailAddress
import com.nsp.dashboard.identity.domain.IdentityErrors
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.domain.User
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.identity.usecase.port.PasswordHasherPort
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

data class CreateUserInput(
    val name: String,
    val email: String,
    val password: String,
    val role: Role,
)

@Component
class CreateUserUseCase(
    private val users: UserRepositoryPort,
    private val passwordHasher: PasswordHasherPort,
    private val currentUser: CurrentUserProvider,
    private val clock: Clock,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(input: CreateUserInput): User {
        if (users.existsByEmail(EmailAddress.normalize(input.email))) throw IdentityErrors.userAlreadyExists()

        val saved = users.save(
            User.create(
                name = input.name,
                email = input.email,
                passwordHash = passwordHasher.hash(input.password),
                role = input.role,
                createdBy = currentUser.find()?.id,
                now = clock.instant(),
            ),
        )
        audit.execute(RegisterAuditEntryInput(AuditAction.INSERT, "User", "Criou usuário: ${saved.name} ([email])"))
        return saved
    }
}
