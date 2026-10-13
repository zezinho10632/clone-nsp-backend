package com.nsp.dashboard.notifications.adapter.rest

import com.nsp.dashboard.notifications.domain.*
import com.nsp.dashboard.shared.web.ApiErrors
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.core.annotation.Order
import org.springframework.web.bind.annotation.*

@RestControllerAdvice
@Order(-1)
class NotificationExceptionHandler(private val mapper: NotificationMapper) {
    @ExceptionHandler(DuplicateNotificationException::class)
    fun duplicate(ex: DuplicateNotificationException, request: HttpServletRequest) = ResponseEntity.status(HttpStatus.CONFLICT).body(
        ApiErrors.body("DUPLICATE_RESOURCE", ex.message!!, mapOf("conflictingResource" to mapper.toResponse(ex.conflictingResource)), request))
    @ExceptionHandler(NotificationValidationException::class)
    fun validation(ex: NotificationValidationException, request: HttpServletRequest) = ResponseEntity.badRequest().body(ApiErrors.body(ex.code, ex.message, ex.details, request))
}
