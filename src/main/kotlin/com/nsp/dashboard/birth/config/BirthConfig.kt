package com.nsp.dashboard.birth.config

import com.nsp.dashboard.birth.adapter.persistence.*
import com.nsp.dashboard.birth.usecase.port.*
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import tools.jackson.databind.ObjectMapper

@Configuration(proxyBeanMethods = false)
class BirthConfig {
    @Bean fun birthRepository(jdbc: NamedParameterJdbcTemplate, mapper: ObjectMapper): BirthRepositoryPort = BirthPersistenceAdapter(jdbc,mapper)
    @Bean fun birthImportBatches(jdbc: NamedParameterJdbcTemplate, mapper: ObjectMapper): BirthImportBatchPort = BirthImportBatchPersistenceAdapter(jdbc,mapper)
    @Bean fun birthColumnAliases(jdbc: NamedParameterJdbcTemplate): BirthColumnAliasPort = BirthColumnAliasPersistenceAdapter(jdbc)
    @Bean fun birthMonthDeletions(jdbc: NamedParameterJdbcTemplate): BirthMonthDeletionPort = BirthMonthDeletionPersistenceAdapter(jdbc)
}
