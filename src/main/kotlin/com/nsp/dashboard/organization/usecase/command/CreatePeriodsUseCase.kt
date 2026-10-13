package com.nsp.dashboard.organization.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.organization.domain.Period
import com.nsp.dashboard.organization.usecase.port.PeriodRepositoryPort
import com.nsp.dashboard.organization.usecase.port.SectorRepositoryPort
import com.nsp.dashboard.shared.domain.NotFoundException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.util.UUID

data class CreatePeriodsInput(val years: List<Int>, val sectorIds: List<UUID>, val startMonth: Int, val endMonth: Int)
data class CreatePeriodsResult(val created: Int, val ignored: Int, val failed: List<String>, val years: List<Int>, val sectors: List<String>, val createdIds: List<UUID>)

@Component
class CreatePeriodsUseCase(
    private val sectors: SectorRepositoryPort,
    private val periods: PeriodRepositoryPort,
    private val clock: Clock,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(input: CreatePeriodsInput): CreatePeriodsResult {
        require(input.years.size in 1..5 && input.years.all { it in 2000..2100 })
        require(input.sectorIds.isNotEmpty())
        require(input.startMonth in 1..12 && input.endMonth in input.startMonth..12)
        // não observado: setor inexistente rejeita o lote inteiro antes de gravar; nenhuma criação parcial.
        val selected = input.sectorIds.distinct().map { sectors.findById(it) ?: throw NotFoundException("Sector", it) }
        val years = input.years.distinct()
        val ids = mutableListOf<UUID>()
        var ignored = 0
        val now = clock.instant()
        for (sector in selected) for (year in years) for (month in input.startMonth..input.endMonth) {
            val period = Period.create(sector.id, month, year, now)
            if (periods.insertIfAbsent(period)) ids.add(period.id) else ignored++
        }
        audit.execute(RegisterAuditEntryInput(AuditAction.BATCH_CREATE, "Period", "Criou ${ids.size} períodos, ${ignored} ignorados, 0 falhas"))
        return CreatePeriodsResult(ids.size, ignored, emptyList(), years, selected.map { it.name }, ids)
    }
}
