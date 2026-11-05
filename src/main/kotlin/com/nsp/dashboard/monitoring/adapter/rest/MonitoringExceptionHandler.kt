package com.nsp.dashboard.monitoring.adapter.rest

import com.nsp.dashboard.monitoring.domain.MonitoringClosedException
import com.nsp.dashboard.monitoring.domain.MonitoringUnitApprovedException
import com.nsp.dashboard.shared.web.ApiErrors
import jakarta.servlet.http.HttpServletRequest
import org.springframework.core.annotation.Order
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
@Order(-2)
class MonitoringExceptionHandler {
    @ExceptionHandler(MonitoringClosedException::class)
    fun closed(ex: MonitoringClosedException, request: HttpServletRequest) = ResponseEntity.status(423).body(ApiErrors.body(ex.code, ex.message, null, request))

    @ExceptionHandler(MonitoringUnitApprovedException::class)
    fun approved(ex: MonitoringUnitApprovedException, request: HttpServletRequest) = ResponseEntity.status(409).body(ApiErrors.body(ex.code, ex.message, null, request))
}
