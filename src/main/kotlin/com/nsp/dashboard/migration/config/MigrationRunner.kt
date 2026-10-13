package com.nsp.dashboard.migration.config

import com.nsp.dashboard.migration.usecase.command.LoadMigrationUseCase
import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import java.nio.file.Files
import java.nio.file.Path

@ConfigurationProperties("nsp.migration")
data class MigrationProperties(val sourceDir: String = "", val dryRun: Boolean = true, val reportFile: String? = null)

@Component
@Profile("migration & !dev & !test")
@EnableConfigurationProperties(MigrationProperties::class)
class MigrationRunner(private val properties: MigrationProperties, private val load: LoadMigrationUseCase) : ApplicationRunner {
    override fun run(args: ApplicationArguments) {
        require(properties.sourceDir.isNotBlank()) { "nsp.migration.source-dir é obrigatória" }
        val directory = Path.of(properties.sourceDir).toRealPath()
        require(!directory.startsWith(Path.of("").toRealPath())) { "O acervo deve ficar fora do repositório do backend" }
        val report = load.execute(directory, properties.dryRun)
        val rendered = report.render()
        LoggerFactory.getLogger(javaClass).info("\n{}", rendered)
        properties.reportFile?.let { Files.writeString(Path.of(it), rendered) }
        check(report.divergences.isEmpty()) { "Migração abortada: ${report.divergences.joinToString()}" }
    }
}
