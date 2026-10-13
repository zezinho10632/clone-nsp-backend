package com.nsp.dashboard.identity.usecase.query

import com.nsp.dashboard.identity.domain.Permission
import com.nsp.dashboard.identity.usecase.port.PermissionRepositoryPort
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
class ListPermissionsQuery(
    private val permissions: PermissionRepositoryPort,
) {
    @Transactional(readOnly = true)
    fun execute(pageable: Pageable): Page<Permission> = permissions.findAll(pageable)
}
