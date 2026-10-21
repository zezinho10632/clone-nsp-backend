package com.nsp.dashboard.xray.config

import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.xray.adapter.persistence.XrayPersistenceAdapter
import com.nsp.dashboard.xray.usecase.authorization.XrayAccessPolicy
import com.nsp.dashboard.xray.usecase.command.WriteXrayReadingUseCase
import com.nsp.dashboard.xray.usecase.port.*
import com.nsp.dashboard.xray.usecase.query.GetXrayRunQuery
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import tools.jackson.databind.ObjectMapper
import java.time.Clock

@Configuration(proxyBeanMethods = false)
class XrayConfig {
    @Bean fun xrayRepository(jdbc: NamedParameterJdbcTemplate, mapper: ObjectMapper): XrayRepositoryPort = XrayPersistenceAdapter(jdbc,mapper)
    @Bean fun writeXrayReading(repository: XrayRepositoryPort, access: XrayAccessPolicy, full: GetXrayRunQuery,
        narrator: XrayNarratorPort, codec: XrayReadingCodecPort, audit: RegisterAuditEntryUseCase, clock: Clock,
        @Value("\${nsp.ai.max-requests-per-user-per-hour:12}") limit: Int) = WriteXrayReadingUseCase(repository,access,full,narrator,codec,audit,clock,limit)
}
