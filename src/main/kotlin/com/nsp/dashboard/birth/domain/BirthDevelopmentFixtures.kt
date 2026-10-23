package com.nsp.dashboard.birth.domain

import java.time.Instant
import java.util.UUID

/** Deterministic, fictional records only. */
object BirthDevelopmentFixtures {
    fun generate(ownerId: UUID, ownerName: String): List<BirthChecklist> = (0 until 24).map { i ->
        val month = 4 + i / 4
        val date = "2026-%02d-%02d".format(month,1 + i % 4)
        val system = i >= 21
        val questions = when (i % 4) {
            0 -> emptyList()
            1 -> BirthCatalog.questions.take(7)
            2 -> BirthCatalog.questions.take(24)
            else -> BirthCatalog.questions
        }
        val answers = questions.filter { it.type != "multi" }.associate { q -> q.key to
            if (q.type == "risk") BirthCatalog.risks[i % 3] else if ((i + BirthCatalog.questions.indexOf(q)) % 5 == 0) "NÃO" else "SIM" }
        val multi = questions.filter { it.type == "multi" }.associate { it.key to it.options!!.take(if (i % 2 == 0) 1 else it.options.size) }
        val now = Instant.parse("${date}T12:00:00Z")
        BirthChecklist(id = "FICTICIO-P%02d".format(i+1),competence = date.take(7),origin = if (system) "sistema" else "planilha",
            birthDate = date,collectionDate = date,submittedAt = if (system) null else "$date 12:00:00",answers = answers,multi = multi,
            bloodLossMl = if (i % 3 == 0) null else 200.0 + i * 10, bloodLossIc = if (i % 3 == 0) null else 1.0,
            responsible = if (system) ownerName else "Responsável fictício ${1+i%2}",row = if (system) null else i+2,
            userId = if (system) ownerId else null,userName = if (system) ownerName else null,
            createdAt = if (system) now else null,updatedAt = if (system) now else null)
    }
}
