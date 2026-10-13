package com.nsp.dashboard.indicators.adapter.rest

import com.nsp.dashboard.indicators.domain.*
import com.nsp.dashboard.shared.web.ApiErrors
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.core.annotation.Order
import org.springframework.web.bind.annotation.*

@RestControllerAdvice
@Order(-1)
class IndicatorExceptionHandler {
    @ExceptionHandler(DuplicateIndicatorException::class)
    fun duplicate(ex: DuplicateIndicatorException, request: HttpServletRequest) = ResponseEntity.status(HttpStatus.CONFLICT).body(
        ApiErrors.body("DUPLICATE_RESOURCE", ex.message!!, mapOf("conflictingResource" to IndicatorMapper.toResponse(ex.conflictingResource)), request),
    )
    @ExceptionHandler(IndicatorValidationException::class)
    fun validation(ex: IndicatorValidationException, request: HttpServletRequest) = ResponseEntity.badRequest().body(ApiErrors.body(ex.code, ex.message, ex.details, request))
}
