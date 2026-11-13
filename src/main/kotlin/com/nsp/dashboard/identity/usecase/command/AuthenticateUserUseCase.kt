package com.nsp.dashboard.identity.usecase.command

import com.nsp.dashboard.identity.domain.ClientDevice
import com.nsp.dashboard.identity.domain.EmailAddress
import com.nsp.dashboard.identity.domain.IdentityErrors
import com.nsp.dashboard.identity.domain.User
import com.nsp.dashboard.identity.usecase.port.PasswordHasherPort
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

data class AuthenticateUserInput(
    val email: String,
    val password: String,
    /** O aparelho que está entrando, para a lista de dispositivos conectados. */
    val client: ClientDevice = ClientDevice.UNKNOWN,
)

data class AuthenticatedSession(
    val user: User,
    val tokens: TokenPair,
)

@Component
class AuthenticateUserUseCase(
    private val users: UserRepositoryPort,
    private val passwordHasher: PasswordHasherPort,
    private val sessionTokenIssuer: SessionTokenIssuer,
    private val clock: java.time.Clock = java.time.Clock.systemUTC(),
) {
    // Comparado quando o e-mail não existe, para o tempo de resposta não revelar quais e-mails têm conta.
    private val absentUserHash: String by lazy { passwordHasher.hash("senha-de-usuario-inexistente") }

    @Transactional
    fun execute(input: AuthenticateUserInput): AuthenticatedSession {
        val user = users.findByEmail(EmailAddress.normalize(input.email))
        val passwordMatches = passwordHasher.matches(input.password, user?.passwordHash ?: absentUserHash)

        // Usuário inativo responde igual a senha errada (observado: INVALID_CREDENTIALS nos dois casos).
        if (user == null || !passwordMatches || !user.active) throw IdentityErrors.invalidCredentials()

        user.lastAccessAt = clock.instant()
        return AuthenticatedSession(users.save(user), sessionTokenIssuer.open(user, input.client))
    }
}
