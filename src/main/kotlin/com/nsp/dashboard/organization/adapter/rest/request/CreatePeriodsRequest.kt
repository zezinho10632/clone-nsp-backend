package com.nsp.dashboard.organization.adapter.rest.request

import jakarta.validation.constraints.*
import java.util.UUID

// não observado: meses, setores e intervalo são validados integralmente (D3).
@ValidPeriodMonthRange
data class CreatePeriodsRequest(
    @field:Size(min = 1, max = 5, message = "Informe entre 1 e 5 anos")
    @field:ValidPeriodYears val years: List<Int>,
    @field:Size(min = 1, message = "Informe pelo menos um setor")
    @field:ValidPeriodSectors val sectorIds: List<UUID>,
    @field:Min(1, message = "mês deve estar entre 1 e 12")
    @field:Max(12, message = "mês deve estar entre 1 e 12") val startMonth: Int,
    @field:Min(1, message = "mês deve estar entre 1 e 12")
    @field:Max(12, message = "mês deve estar entre 1 e 12") val endMonth: Int,
)
