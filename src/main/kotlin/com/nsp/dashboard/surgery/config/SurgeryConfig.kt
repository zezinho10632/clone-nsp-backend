package com.nsp.dashboard.surgery.config

import com.nsp.dashboard.surgery.adapter.persistence.SurgeryPersistenceAdapter
import com.nsp.dashboard.surgery.usecase.port.SurgeryRepositoryPort
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import tools.jackson.databind.ObjectMapper

@Configuration(proxyBeanMethods = false)
class SurgeryConfig {
    @Bean fun surgeryRepository(jdbc: NamedParameterJdbcTemplate, mapper: ObjectMapper): SurgeryRepositoryPort = SurgeryPersistenceAdapter(jdbc,mapper)
}
