package com.nsp.dashboard.indicators.usecase.query

import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.indicators.usecase.port.IndicatorRepositoryPort
import com.nsp.dashboard.shared.domain.NotFoundException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Component
class GetIndicatorQuery(private val records: IndicatorRepositoryPort) {
    @Transactional(readOnly = true)
    fun execute(kind: IndicatorKind, id: UUID) = records.findById(kind, id) ?: throw NotFoundException(kind.resource, id)
}
