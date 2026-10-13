package com.nsp.dashboard.identity.config

import com.nsp.dashboard.identity.domain.EmailAddress
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.domain.User
import com.nsp.dashboard.identity.usecase.port.PasswordHasherPort
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.stereotype.Component
import org.springframework.context.annotation.Profile
import java.time.Clock

/**
 * Garante as contas de `nsp.security.bootstrap-users` na subida. Só cria as
 * que faltam: nunca altera senha, papel ou estado de uma conta existente.
 *
 * Sem isso um banco novo não teria como receber o primeiro login — criar
 * usuário exige estar autenticado com `USER_CREATE`.
 */
@Component
@Profile("!migration")
class BootstrapUsersRunner(
    private val properties: IdentitySecurityProperties,
    private val users: UserRepositoryPort,
    private val passwordHasher: PasswordHasherPort,
    private val clock: Clock,
) : ApplicationRunner {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun run(args: ApplicationArguments) {
        properties.bootstrapUsers.forEach { account ->
            if (!users.existsByEmail(EmailAddress.normalize(account.email))) {
                val user = users.save(
                    User.create(
                        name = account.name,
                        email = account.email,
                        passwordHash = passwordHasher.hash(account.password),
                        role = Role.valueOf(account.role),
                        createdBy = null,
                        now = clock.instant(),
                    ),
                )
                log.info("Conta de bootstrap criada: id={} papel={}", user.id, user.role)
            }
        }
    }
}
