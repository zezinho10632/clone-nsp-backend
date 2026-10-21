package com.nsp.dashboard.xray.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import com.nsp.dashboard.xray.domain.*
import com.nsp.dashboard.xray.usecase.authorization.XrayAccessPolicy
import com.nsp.dashboard.xray.usecase.port.*
import com.nsp.dashboard.xray.usecase.query.GetXrayRunQuery
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.UUID

/** Aberta porque é criada por @Bean (recebe o limite por hora) e precisa do proxy de @Transactional. */
open class WriteXrayReadingUseCase(private val repository: XrayRepositoryPort, private val access: XrayAccessPolicy,
    private val full: GetXrayRunQuery, private val narrator: XrayNarratorPort, private val codec: XrayReadingCodecPort,
    private val audit: RegisterAuditEntryUseCase, private val clock: Clock, private val maxRequestsPerHour: Int) {
    private val requests = mutableMapOf<UUID, ArrayDeque<Instant>>()
    @Transactional
    open fun execute(id: UUID, source: String?): XrayFullRun {
        val user = access.requireAccess(); val current = full.execute(id)
        if (source !in setOf("ia", "regras")) throw XrayBadRequest("Fonte da leitura inválida")
        var model: String? = null
        val reading = if (source == "regras") XrayRuleReading.read(current.run.analysis, current.run.scopeLabel) else {
            synchronized(requests) {
                val cutoff = clock.instant().minus(Duration.ofHours(1))
                requests.entries.removeIf { (_, times) -> while (times.firstOrNull()?.let { it <= cutoff } == true) times.removeFirst(); times.isEmpty() }
                val times = requests.getOrPut(user.id) { ArrayDeque() }
                if (times.size >= maxRequestsPerHour) throw XrayAiUnavailable("Limite de leituras por IA atingido. Tente novamente mais tarde.")
                times.addLast(clock.instant())
            }
            when (val result = narrator.narrate(XrayReadingPrompt(codec).create(current))) {
                XrayNarration.Disabled -> throw XrayAiUnavailable("A IA está desativada ou não configurada. Use a leitura por regras.")
                XrayNarration.RateLimited -> throw XrayAiUnavailable("A cota da IA foi esgotada. Tente novamente mais tarde ou use a leitura por regras.")
                XrayNarration.Failed -> throw XrayAiUnavailable("Não foi possível gerar a leitura pela IA. Tente novamente mais tarde.")
                is XrayNarration.Written -> { model = result.model.take(60).ifEmpty { null }; codec.parse(result.json) ?: throw XrayAiInvalid() }
            }
        }
        // Nenhuma escrita ocorre antes da resposta validada. Falha não altera leitura, eventos nem auditoria.
        repository.lockWrites()
        val ts = clock.instant()
        repository.updateReading(current.run.copy(narrative = reading, narrativeSource = source!!, narrativeAt = ts, narrativeBy = user.name, narrativeModel = model))
        repository.appendEvent(XrayEvent(ts = ts, kind = "leitura", runId = id, userEmail = user.email, userName = user.name,
            detail = if (source == "ia") "Leitura escrita por IA${model?.let { " ($it)" } ?: ""}" else "Leitura automática do sistema (regras)"))
        audit.execute(RegisterAuditEntryInput(AuditAction.XRAY_READING, "Raio-X", "Execução #${current.run.number}: leitura ${if (source == "ia") "por IA" else "por regras"}"))
        return full.execute(id)
    }
}
