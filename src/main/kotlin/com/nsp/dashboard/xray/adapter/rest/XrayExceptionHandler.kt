package com.nsp.dashboard.xray.adapter.rest

import com.nsp.dashboard.shared.web.ApiErrors
import com.nsp.dashboard.xray.domain.*
import jakarta.servlet.http.HttpServletRequest
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@Order(0)
@RestControllerAdvice
class XrayExceptionHandler {
    @ExceptionHandler(XrayBadRequest::class)
    fun invalid(ex: XrayBadRequest, request: HttpServletRequest) = ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiErrors.body(ex.code,ex.message,null,request))
    @ExceptionHandler(XrayMissing::class)
    fun missing(ex: XrayMissing, request: HttpServletRequest) = ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiErrors.body(ex.code,ex.message,null,request))
    @ExceptionHandler(XrayAiUnavailable::class)
    fun unavailable(ex: XrayAiUnavailable, request: HttpServletRequest) = ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ApiErrors.body(ex.code,ex.message,null,request))
    @ExceptionHandler(XrayAiInvalid::class)
    fun malformed(ex: XrayAiInvalid, request: HttpServletRequest) = ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(ApiErrors.body(ex.code,ex.message,null,request))
}
