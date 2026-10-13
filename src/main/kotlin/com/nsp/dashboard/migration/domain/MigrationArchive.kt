package com.nsp.dashboard.migration.domain

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.time.Instant
import java.util.Locale
import java.util.UUID

data class MigrationRow(val table: String, val values: Map<String, Any?>, val origin: String, val generatedId: Boolean = false)
data class MigrationArchive(val rows: List<MigrationRow>, val permissions: List<Map<String, Any?>>,
    val roles: Map<String, List<Map<String, Any?>>>, val ignored: Map<String, Int>, val notes: Set<String>)
data class Reconciliation(var read: Int = 0, var inserted: Int = 0, var existing: Int = 0, var ignored: Int = 0)
class MigrationReport(val dryRun: Boolean) {
    val tables = linkedMapOf<String, Reconciliation>()
    val notes = linkedSetOf<String>()
    val divergences = mutableListOf<String>()
    var committed = false
    var generatedAuditSummaries = 0
    fun render(): String = buildString {
        appendLine("Migração: dry-run=$dryRun committed=$committed (inseridos em dry-run são simulados e revertidos)")
        appendLine("tabela | lidos | inseridos | já existentes | ignorados")
        tables.forEach { (table, c) -> appendLine("$table | ${c.read} | ${c.inserted} | ${c.existing} | ${c.ignored}") }
        if (generatedAuditSummaries > 0) appendLine("NOTA: $generatedAuditSummaries resumo técnico gerado em audit_logs, incluído em inseridos; não é registro lido do acervo.")
        notes.forEach { appendLine("NOTA: $it") }
        divergences.forEach { appendLine("DIVERGÊNCIA: $it") }
    }
}

object MigrationRules {
    // Namespace DNS padrão de UUID v5; a chave inclui tabela e componentes naturais.
    fun deterministicId(key: String): UUID {
        val namespace = UUID.fromString("6ba7b810-9dad-11d1-80b4-00c04fd430c8")
        val bytes = MessageDigest.getInstance("SHA-1").digest(ByteBuffer.allocate(16).putLong(namespace.mostSignificantBits)
            .putLong(namespace.leastSignificantBits).array() + key.toByteArray(Charsets.UTF_8)).copyOf(16)
        bytes[6] = ((bytes[6].toInt() and 15) or 80).toByte()
        bytes[8] = ((bytes[8].toInt() and 63) or 128).toByte()
        val buffer = ByteBuffer.wrap(bytes)
        return UUID(buffer.long, buffer.long)
    }
    fun hasData(id: UUID?, values: Collection<Number?>) = id != null || values.any { it != null && it.toDouble() != 0.0 }
    private fun key(name: String) = name.trim().lowercase(Locale.ROOT).replace(Regex("[-_/()\\s]"), "")
    fun resolveSector(id: UUID?, name: String?, sectors: Map<UUID, String>, aliases: Map<String, String>): UUID {
        if (id != null) {
            require(id in sectors) { "FK órfã: setor $id" }
            return id // O ID histórico é a evidência principal; nomes antigos não reidentificam um setor.
        }
        val raw = requireNotNull(name) { "Setor não resolvido" }
        val canonical = aliases.entries.firstOrNull { key(it.key) == key(raw) }?.value ?: raw
        return sectors.entries.singleOrNull { key(it.value) == key(canonical) }?.key
            ?: error("Setor não resolvido: $raw")
    }
    fun validate(archive: MigrationArchive) {
        val grouped = archive.rows.groupBy { it.table }
        grouped.forEach { (table, rows) ->
            require(rows.map { it.values["id"] }.distinct().size == rows.size) { "ID duplicado em $table" }
        }
        fun ids(table: String) = grouped[table].orEmpty().map { it.values["id"] }.toSet()
        val sectors = ids("sectors")
        val periods = grouped["periods"].orEmpty().associate { it.values["id"] to it.values }
        archive.rows.forEach { row ->
            val v = row.values
            v["sector_id"]?.let { require(it in sectors) { "FK órfã em ${row.origin}: setor $it" } }
            v["period_id"]?.let {
                val period = requireNotNull(periods[it]) { "FK órfã em ${row.origin}: período $it" }
                require(period["sector_id"] == v["sector_id"]) { "Setor divergente do período em ${row.origin}" }
            }
            for ((field, table) in mapOf("classification_id" to "classifications", "professional_category_id" to "professional_categories", "created_by" to "users")) {
                // created_by em cadastros e auditoria é snapshot histórico, não FK (V1/V3/V4).
                if (field == "created_by" && row.table in setOf("users", "sectors")) continue
                v[field]?.let { require(it in ids(table)) { "FK órfã em ${row.origin}: $field=$it" } }
            }
            v.forEach { (field, value) ->
                if (value is Number) {
                    val n = value.toDouble()
                    require(n.isFinite()) { "Número inválido em ${row.origin}: $field" }
                    if (row.table in setOf("compliance_indicators", "fall_risk_assessments", "pressure_injury_risk_assessments") || field == "notification_percentage")
                        require(n in 0.0..100.0) { "Percentual fora de 0–100 em ${row.origin}: $field" }
                }
                if (value is Instant) require(value.nano % 1000 == 0) { "Timestamp excede precisão PostgreSQL em ${row.origin}: $field" }
            }
        }
    }
}
