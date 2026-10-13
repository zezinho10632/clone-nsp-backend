package com.nsp.dashboard.shared.web

import com.fasterxml.jackson.annotation.JsonPropertyOrder

/**
 * Envelope de resposta de sucesso, conforme observado no serviço analisado:
 *
 * ```json
 * { "data": <payload>, "message": null, "success": true }
 * ```
 *
 * A ordem dos campos importa para fidelidade do contrato.
 */
@JsonPropertyOrder("data", "message", "success")
data class ApiResponse<T>(
    val data: T?,
    val message: String? = null,
    val success: Boolean = true,
) {
    companion object {
        fun <T> ok(data: T?): ApiResponse<T> = ApiResponse(data = data)
        fun <T> ok(data: T?, message: String): ApiResponse<T> = ApiResponse(data = data, message = message)
    }
}

/**
 * Envelope de erro:
 *
 * ```json
 * { "success": false,
 *   "error": { "code": ..., "message": ..., "details": ...,
 *              "requestId": ..., "timestamp": ... } }
 * ```
 */
@JsonPropertyOrder("success", "error")
data class ApiErrorResponse(
    val success: Boolean = false,
    val error: ApiError,
)

@JsonPropertyOrder("code", "message", "details", "requestId", "timestamp")
data class ApiError(
    val code: String,
    val message: String,
    val details: Any? = null,
    val requestId: String,
    /** ISO-8601 em UTC, ex.: `2026-10-12T05:28:14.453529928Z`. */
    val timestamp: String,
)
