package com.nsp.dashboard.identity.adapter.rest

import com.nsp.dashboard.identity.domain.ClientDevice
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpHeaders

/**
 * Lê da requisição o que identifica o aparelho. A API fica atrás de proxy (Cloudflare), então o IP de quem chamou vem
 * nos cabeçalhos do proxy; o endereço da conexão é o último recurso. São dados informados por quem chama: servem para
 * a pessoa reconhecer o aparelho, não para decidir acesso.
 */
object ClientDeviceResolver {
    fun from(request: HttpServletRequest, deviceId: String?): ClientDevice = ClientDevice.of(
        deviceId = deviceId,
        userAgent = request.getHeader(HttpHeaders.USER_AGENT),
        ip = request.getHeader("CF-Connecting-IP")?.takeIf { it.isNotBlank() }
            ?: request.getHeader("X-Forwarded-For")?.substringBefore(',')?.takeIf { it.isNotBlank() }
            ?: request.remoteAddr,
    )
}
