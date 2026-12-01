package com.nsp.dashboard.monitoring.config

import com.nsp.dashboard.monitoring.adapter.persistence.MonitoringPersistenceAdapter
import com.nsp.dashboard.monitoring.adapter.persistence.MonitoringColumnAliasPersistenceAdapter
import com.nsp.dashboard.monitoring.adapter.persistence.MonitoringImportBatchPersistenceAdapter
import com.nsp.dashboard.monitoring.adapter.persistence.MonitoringSectorAliasPersistenceAdapter
import com.nsp.dashboard.monitoring.adapter.spreadsheet.PoiMonitoringWorkbookReader
import com.nsp.dashboard.monitoring.usecase.port.MonitoringColumnAliasPort
import com.nsp.dashboard.monitoring.usecase.port.MonitoringImportBatchPort
import com.nsp.dashboard.monitoring.usecase.port.MonitoringSectorAliasPort
import com.nsp.dashboard.monitoring.usecase.port.MonitoringWorkbookReaderPort
import com.nsp.dashboard.monitoring.adapter.spreadsheet.PoiMonitoringWorkbookWriter
import com.nsp.dashboard.monitoring.usecase.port.MonitoringWorkbookWriterPort
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import tools.jackson.databind.ObjectMapper

@Configuration(proxyBeanMethods = false)
class MonitoringConfig {
    @Bean
    fun monitoringWorkbookWriter(): MonitoringWorkbookWriterPort = PoiMonitoringWorkbookWriter()

    @Bean
    fun monitoringRepository(jdbc: NamedParameterJdbcTemplate, mapper: ObjectMapper): MonitoringRepositoryPort = MonitoringPersistenceAdapter(jdbc, mapper)

    @Bean
    fun monitoringWorkbookReader(): MonitoringWorkbookReaderPort = PoiMonitoringWorkbookReader()

    @Bean
    fun monitoringSectorAliases(jdbc: NamedParameterJdbcTemplate): MonitoringSectorAliasPort = MonitoringSectorAliasPersistenceAdapter(jdbc)

    @Bean
    fun monitoringImportBatches(jdbc: NamedParameterJdbcTemplate, mapper: ObjectMapper): MonitoringImportBatchPort = MonitoringImportBatchPersistenceAdapter(jdbc, mapper)

    @Bean
    fun monitoringColumnAliases(jdbc: NamedParameterJdbcTemplate): MonitoringColumnAliasPort = MonitoringColumnAliasPersistenceAdapter(jdbc)
}
