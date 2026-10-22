package com.nsp.dashboard.surgery.adapter.seed

import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.domain.User
import com.nsp.dashboard.identity.usecase.port.PasswordHasherPort
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import com.nsp.dashboard.surgery.usecase.command.SeedSurgeryChecklistsUseCase
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Component
@Profile("dev")
class SurgeryDevelopmentSeedRunner(private val users: UserRepositoryPort, private val passwords: PasswordHasherPort,
    private val seed: SeedSurgeryChecklistsUseCase): ApplicationRunner {
    @Transactional
    override fun run(args: ApplicationArguments) {
        val email = "colaboradora@nsp.local"
        val ts = Instant.parse("2026-01-01T00:00:00Z")
        val user = users.findByEmail(email) ?: users.save(User(
            id = UUID.fromString("d588a423-53d2-5fc3-b8f6-e43690b3c243"), name = "Colaboradora de Desenvolvimento", email = email,
            passwordHash = passwords.hash("nsp-dev-colaboradora"), role = Role.COLLABORATOR, createdAt = ts, updatedAt = ts))
        seed.execute(user.id,user.name)
    }
}
