package com.nsp.dashboard.assistant.domain

import com.nsp.dashboard.shared.domain.ValidationException
import java.time.Instant
import java.util.UUID

enum class SupportRequestStatus { OPEN, RESOLVED }

/** Pedido que o chat não resolveu, mandado ao NSP pela própria pessoa. Só texto: a conversa vira um resumo, sem anexo. */
data class SupportRequest(
    val id: UUID, val requestedBy: UUID, val requestedByName: String, val requestedAt: Instant, val screen: String?,
    val message: String, val conversation: String, val status: SupportRequestStatus = SupportRequestStatus.OPEN,
    val resolvedBy: UUID? = null, val resolvedByName: String? = null, val resolvedAt: Instant? = null,
) {
    fun resolve(by: UUID, name: String, at: Instant): SupportRequest {
        if (status == SupportRequestStatus.RESOLVED) throw ValidationException("status", "Este pedido já foi marcado como resolvido")
        return copy(status = SupportRequestStatus.RESOLVED, resolvedBy = by, resolvedByName = name, resolvedAt = at)
    }

    companion object {
        const val MAX_MESSAGE = 2000
        const val MAX_CONVERSATION = 6000
        private const val MAX_TURNS = 8

        fun message(text: String?): String {
            val clean = text?.trim().orEmpty()
            if (clean.isEmpty()) throw ValidationException("message", "Escreva o pedido")
            if (clean.length > MAX_MESSAGE) throw ValidationException("message", "O pedido pode ter até $MAX_MESSAGE caracteres")
            return clean
        }

        /** Resumo das últimas trocas ("Pessoa: ..." / "Assistente: ..."), cortado no tamanho máximo. */
        fun summarize(turns: List<Pair<Boolean, String>>): String =
            turns.takeLast(MAX_TURNS).joinToString("\n") { (fromUser, text) -> "${if (fromUser) "Pessoa" else "Assistente"}: ${text.trim().take(700)}" }.take(MAX_CONVERSATION)
    }
}
