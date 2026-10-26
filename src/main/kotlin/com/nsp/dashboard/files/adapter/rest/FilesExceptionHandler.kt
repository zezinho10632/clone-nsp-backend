package com.nsp.dashboard.files.adapter.rest

import com.nsp.dashboard.files.domain.*
import com.nsp.dashboard.shared.web.ApiErrors
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.multipart.MaxUploadSizeExceededException

@org.springframework.core.annotation.Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
class FilesExceptionHandler {
    @ExceptionHandler(SpreadsheetValidationException::class)
    fun validation(ex: SpreadsheetValidationException, request: HttpServletRequest) =
        ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiErrors.body(ex.code, ex.message, ex.details, request))
    @ExceptionHandler(NotANotificationListException::class)
    fun notAList(ex: NotANotificationListException, request: HttpServletRequest) =
        ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiErrors.body(ex.code, ex.message, null, request))
    @ExceptionHandler(SpreadsheetBadRequest::class)
    fun badRequest(ex: SpreadsheetBadRequest, request: HttpServletRequest) =
        ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiErrors.body(ex.code, ex.message, null, request))
    @ExceptionHandler(MaxUploadSizeExceededException::class)
    fun tooLarge(ex: MaxUploadSizeExceededException, request: HttpServletRequest) =
        ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiErrors.body("VALIDATION_ERROR", "Erro de validação",
            mapOf("fields" to listOf(mapOf("field" to "file", "message" to "deve ter no máximo 10 MB"))), request)) // não observado
}
