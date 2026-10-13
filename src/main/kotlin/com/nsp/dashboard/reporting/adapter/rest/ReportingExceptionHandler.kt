package com.nsp.dashboard.reporting.adapter.rest

import com.nsp.dashboard.reporting.domain.ReportingBadRequest
import com.nsp.dashboard.shared.web.ApiErrors
import jakarta.servlet.http.HttpServletRequest
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@Order(0)
@RestControllerAdvice
class ReportingExceptionHandler {
    @ExceptionHandler(ReportingBadRequest::class)
    fun badRequest(ex: ReportingBadRequest, request: HttpServletRequest) =
        ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiErrors.body(ex.code, ex.message, null, request))
}
