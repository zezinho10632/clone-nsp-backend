package com.nsp.dashboard.surgery.config

import com.nsp.dashboard.surgery.adapter.persistence.*
import com.nsp.dashboard.surgery.usecase.port.*
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import tools.jackson.databind.ObjectMapper

@Configuration(proxyBeanMethods = false)
class SurgeryConfig {
    @Bean fun surgeryRepository(jdbc: NamedParameterJdbcTemplate, mapper: ObjectMapper): SurgeryRepositoryPort = SurgeryPersistenceAdapter(jdbc,mapper)
    @Bean fun surgeryImportBatches(jdbc: NamedParameterJdbcTemplate, mapper: ObjectMapper): SurgeryImportBatchPort = SurgeryImportBatchPersistenceAdapter(jdbc,mapper)
    @Bean fun surgeryColumnAliases(jdbc: NamedParameterJdbcTemplate): SurgeryColumnAliasPort = SurgeryColumnAliasPersistenceAdapter(jdbc)
    @Bean fun surgeryMonthDeletions(jdbc: NamedParameterJdbcTemplate): SurgeryMonthDeletionPort = SurgeryMonthDeletionPersistenceAdapter(jdbc)
}
