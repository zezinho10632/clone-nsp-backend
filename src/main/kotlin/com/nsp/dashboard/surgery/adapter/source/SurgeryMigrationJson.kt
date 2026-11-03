package com.nsp.dashboard.surgery.adapter.source

import com.nsp.dashboard.migration.domain.MigrationRow
import com.nsp.dashboard.surgery.domain.SurgeryChecklist
import tools.jackson.databind.ObjectMapper
import tools.jackson.core.type.TypeReference
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.util.UUID

/** Optional archive: raw answers and historical date quality are preserved, never revalidated as a new submission. */
object SurgeryMigrationJson {
    fun rows(directory: Path, mapper: ObjectMapper): List<MigrationRow> {
        val file = directory.resolve("surgery.json")
        if (!Files.exists(file)) return emptyList()
        val data = Files.newInputStream(file).use(mapper::readTree)
        require(data.isArray) { "surgery.json deve conter uma lista de checklists" }
        return (0 until data.size()).map { index -> val node = data[index]
            fun text(key: String) = node[key]?.takeUnless { it.isNull }?.asString()
            val values = linkedMapOf<String, Any?>(
                "id" to requireNotNull(text("id")), "competence" to requireNotNull(text("comp")), "origin" to requireNotNull(text("origem")),
                "sector" to text("setor"), "unit" to text("unidade"), "procedure_date" to text("procedimento"),
                "admission_date" to text("admissao"), "collection_date" to text("coleta"), "initials" to text("iniciais"), "record" to text("registro"),
                "answers" to (node["answers"]?.takeUnless { it.isNull }?.toString() ?: "{}"),
                "invalid_dates" to node["datas_invalidas"]?.takeUnless { it.isNull }?.toString(),
                "sheet" to text("aba"), "sheet_row" to node["linha"]?.takeUnless { it.isNull }?.asInt(),
                "created_by" to text("user_id")?.let(UUID::fromString), "created_by_name" to text("user_name"), "updated_by_name" to text("updated_by"),
                "created_at" to text("created_at")?.let(Instant::parse), "updated_at" to text("updated_at")?.let(Instant::parse))
            MigrationRow("surgery_checklists",values,"surgery.json")
        }
    }
    fun checklist(v: Map<String, Any?>, mapper: ObjectMapper) = SurgeryChecklist(
        id = v["id"] as String, competence = v["competence"] as String, origin = v["origin"] as String,
        sector = v["sector"] as String?, unit = v["unit"] as String?, procedureDate = v["procedure_date"] as String?,
        admissionDate = v["admission_date"] as String?, collectionDate = v["collection_date"] as String?,
        initials = (v["initials"] as String?)?.let(com.nsp.dashboard.shared.domain.PatientInitials::of), record = v["record"] as String?,
        answers = mapper.readValue(v["answers"] as String,object: TypeReference<Map<String,String>>() {}),
        invalidDates = (v["invalid_dates"] as String?)?.let { mapper.readValue(it,Any::class.java) }, sheet = v["sheet"] as String?, row = v["sheet_row"] as Int?,
        userId = v["created_by"] as UUID?, userName = v["created_by_name"] as String?, updatedBy = v["updated_by_name"] as String?,
        createdAt = v["created_at"] as Instant?, updatedAt = v["updated_at"] as Instant?)
}
