package com.nsp.dashboard.surgery.usecase.command

import com.nsp.dashboard.surgery.domain.SurgeryDevelopmentFixtures
import com.nsp.dashboard.surgery.usecase.port.SurgeryRepositoryPort
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Component
@Profile("dev")
class SeedSurgeryChecklistsUseCase(private val repository: SurgeryRepositoryPort) {
    @Transactional
    fun execute(ownerId: UUID, ownerName: String) {
        SurgeryDevelopmentFixtures.generate(ownerId,ownerName).forEach { if (repository.get(it.id) == null) repository.save(it) }
    }
}
