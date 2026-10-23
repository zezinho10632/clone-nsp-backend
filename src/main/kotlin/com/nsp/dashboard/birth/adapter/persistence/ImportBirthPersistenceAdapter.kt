package com.nsp.dashboard.birth.adapter.persistence

import com.nsp.dashboard.birth.adapter.source.BirthMigrationJson
import com.nsp.dashboard.birth.usecase.port.ImportBirthPort
import com.nsp.dashboard.birth.usecase.port.BirthRepositoryPort
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

@Component
@Profile("migration & !dev & !test")
class ImportBirthPersistenceAdapter(private val repository: BirthRepositoryPort, private val mapper: ObjectMapper): ImportBirthPort {
    override fun importRecord(values: Map<String,Any?>): Boolean {
        val rec = BirthMigrationJson.checklist(values,mapper)
        val inserted = repository.get(rec.id) == null
        repository.save(rec)
        return inserted
    }
}
