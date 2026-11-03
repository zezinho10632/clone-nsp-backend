package com.nsp.dashboard.birth.adapter.source

import com.nsp.dashboard.migration.domain.MigrationRow
import com.nsp.dashboard.birth.domain.BirthChecklist
import tools.jackson.databind.ObjectMapper
import tools.jackson.core.type.TypeReference
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.util.UUID

/** Optional archive: raw answers and historical metadata are preserved, never revalidated as a new submission. */
object BirthMigrationJson {
    fun rows(directory: Path, mapper: ObjectMapper): List<MigrationRow> {
        val file = directory.resolve("birth.json")
        if (!Files.exists(file)) return emptyList()
        val data = Files.newInputStream(file).use(mapper::readTree)
        require(data.isArray) { "birth.json deve conter uma lista de checklists" }
        return (0 until data.size()).map { index -> val node = data[index]
            fun text(key: String) = node[key]?.takeUnless { it.isNull }?.asString()
            val values = linkedMapOf<String, Any?>(
                "id" to requireNotNull(text("id")), "competence" to requireNotNull(text("comp")), "origin" to requireNotNull(text("origem")),
                "birth_date" to text("parto"), "submitted_at" to text("enviado"), "responsible" to text("responsavel"),
                "collection_date" to text("coleta"), "initials" to text("iniciais"), "record" to text("registro"),
                "answers" to (node["answers"]?.takeUnless { it.isNull }?.toString() ?: "{}"),
                "details" to (node["details"]?.takeUnless { it.isNull }?.toString() ?: "{}"),
                "multi" to (node["multi"]?.takeUnless { it.isNull }?.toString() ?: "{}"),
                "blood_loss_ml" to node["perda_ml"]?.takeUnless { it.isNull }?.asDouble(),
                "blood_loss_ic" to node["perda_ic"]?.takeUnless { it.isNull }?.asDouble(),
                "sheet_row" to node["linha"]?.takeUnless { it.isNull }?.asInt(),
                "created_by" to text("user_id")?.let(UUID::fromString), "created_by_name" to text("user_name"), "updated_by_name" to text("updated_by"),
                "created_at" to text("created_at")?.let(Instant::parse), "updated_at" to text("updated_at")?.let(Instant::parse))
            MigrationRow("birth_checklists",values,"birth.json")
        }
    }
    fun checklist(v: Map<String, Any?>, mapper: ObjectMapper) = BirthChecklist(
        id = v["id"] as String, competence = v["competence"] as String, origin = v["origin"] as String,
        birthDate = v["birth_date"] as String?, submittedAt = v["submitted_at"] as String?, responsible = v["responsible"] as String?,
        collectionDate = v["collection_date"] as String?,
        initials = (v["initials"] as String?)?.let(com.nsp.dashboard.shared.domain.PatientInitials::of), record = v["record"] as String?,
        answers = mapper.readValue(v["answers"] as String,object: TypeReference<Map<String,String>>() {}),
        details = mapper.readValue(v["details"] as String,object: TypeReference<Map<String,String>>() {}),
        multi = mapper.readValue(v["multi"] as String,object: TypeReference<Map<String,List<String>>>() {}),
        bloodLossMl = (v["blood_loss_ml"] as Number?)?.toDouble(), bloodLossIc = (v["blood_loss_ic"] as Number?)?.toDouble(), row = v["sheet_row"] as Int?,
        userId = v["created_by"] as UUID?, userName = v["created_by_name"] as String?, updatedBy = v["updated_by_name"] as String?,
        createdAt = v["created_at"] as Instant?, updatedAt = v["updated_at"] as Instant?)
}
