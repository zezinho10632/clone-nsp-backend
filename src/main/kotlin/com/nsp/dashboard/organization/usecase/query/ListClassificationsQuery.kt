package com.nsp.dashboard.organization.usecase.query

import com.nsp.dashboard.organization.domain.Classification
import com.nsp.dashboard.organization.usecase.port.ClassificationRepositoryPort
import com.nsp.dashboard.shared.domain.NotFoundException
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Component
class ListClassificationsQuery(private val repository: ClassificationRepositoryPort) {
    @Transactional(readOnly = true)
    fun execute(pageable: Pageable) = repository.findAll(pageable)
}
