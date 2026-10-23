package com.nsp.dashboard.birth.usecase.command

import com.nsp.dashboard.birth.domain.BirthDevelopmentFixtures
import com.nsp.dashboard.birth.usecase.port.BirthRepositoryPort
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Component
@Profile("dev")
class SeedBirthChecklistsUseCase(private val repository: BirthRepositoryPort) {
    @Transactional
    fun execute(ownerId: UUID, ownerName: String) {
        BirthDevelopmentFixtures.generate(ownerId,ownerName).forEach { if (repository.get(it.id) == null) repository.save(it) }
    }
}
