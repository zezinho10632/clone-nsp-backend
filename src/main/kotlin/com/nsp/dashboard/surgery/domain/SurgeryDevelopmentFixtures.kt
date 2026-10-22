package com.nsp.dashboard.surgery.domain

import java.time.Instant
import java.util.UUID
import kotlin.random.Random

/** Synthetic data only. No source hospital records are used by this generator. */
object SurgeryDevelopmentFixtures {
    fun generate(ownerId: UUID, ownerName: String): List<SurgeryChecklist> {
        val random = Random(202601)
        return (0 until 36).map { i ->
            val month = (i / 6 + 1).toString().padStart(2,'0')
            val date = "2026-$month-${(i % 6 + 10).toString().padStart(2,'0')}"
            val answers = linkedMapOf<String,String>()
            SurgeryCatalog.questions.forEach { q ->
                if (!(i % 7 == 0 && q.moment != "signin")) {
                    answers[q.key] = when (random.nextInt(10)) { 0,1 -> "NÃO"; 2 -> "NÃO SE APLICA"; else -> "SIM" }
                }
            }
            for (q in SurgeryCatalog.questions) if (q.whenCondition != null && answers.containsKey(q.whenCondition.key) && !q.applies(answers)) answers[q.key] = "NÃO SE APLICA"
            val system = i >= 32
            val ts = Instant.parse("${date}T12:00:00Z")
            SurgeryChecklist(id = "CDEV" + i.toString(36).padStart(4,'0'), competence = "2026-$month", origin = if (system) "sistema" else "planilha",
                sector = if (i % 2 == 0) "HH" else "CC", unit = SurgeryCatalog.units[i % SurgeryCatalog.units.size], procedureDate = date,
                admissionDate = date, collectionDate = date, answers = answers,
                userId = if (system) ownerId else null, userName = if (system) ownerName else null,
                createdAt = ts, updatedAt = ts, sheet = if (system) null else "FICTICIA-$month", row = if (system) null else i + 2)
        }
    }
}
