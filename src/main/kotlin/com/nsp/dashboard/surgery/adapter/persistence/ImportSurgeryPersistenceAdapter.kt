package com.nsp.dashboard.surgery.adapter.persistence

import com.nsp.dashboard.surgery.adapter.source.SurgeryMigrationJson
import com.nsp.dashboard.surgery.usecase.port.ImportSurgeryPort
import com.nsp.dashboard.surgery.usecase.port.SurgeryRepositoryPort
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

@Component
@Profile("migration & !dev & !test")
class ImportSurgeryPersistenceAdapter(private val repository: SurgeryRepositoryPort, private val mapper: ObjectMapper): ImportSurgeryPort {
    override fun importRecord(values: Map<String,Any?>): Boolean {
        val rec = SurgeryMigrationJson.checklist(values,mapper)
        val inserted = repository.get(rec.id) == null
        repository.save(rec)
        return inserted
    }
}
