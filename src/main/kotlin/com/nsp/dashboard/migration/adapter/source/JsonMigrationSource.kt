package com.nsp.dashboard.migration.adapter.source

import com.nsp.dashboard.migration.domain.*
import com.nsp.dashboard.migration.usecase.port.MigrationSourcePort
import com.nsp.dashboard.files.usecase.port.SectorAliasesPort
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.util.UUID
import java.util.Locale

@Component
@Profile("migration & !dev & !test")
class JsonMigrationSource(private val mapper: ObjectMapper, private val aliases: SectorAliasesPort) : MigrationSourcePort {
    override fun read(directory: Path): MigrationArchive = Reader(directory, mapper, aliases.aliases()).read()

    private class Reader(val directory: Path, val mapper: ObjectMapper, val aliases: Map<String, String>) {
        val rows = mutableListOf<MigrationRow>()
        val ignored = linkedMapOf<String, Int>()
        val notes = linkedSetOf<String>()
        lateinit var sectors: Map<UUID, String>
        lateinit var periods: Map<Triple<UUID, Int, Int>, UUID>
        fun readFile(path: Path): JsonNode = Files.newInputStream(path).use(mapper::readTree)
        fun base(file: String) = readFile(directory.resolve("base/$file.json"))
        fun text(node: JsonNode, field: String): String? = node[field]?.takeUnless { it.isNull }?.asString()
        fun uuid(node: JsonNode, field: String) = text(node, field)?.let(UUID::fromString)
        fun value(node: JsonNode, field: String): Any? {
            val v = node[field]?.takeUnless { it.isNull } ?: return null
            return when {
                field == "id" || field.endsWith("Id") || field == "createdBy" -> UUID.fromString(v.asString())
                field.endsWith("At") -> Instant.parse(v.asString())
                v.isBoolean -> v.asBoolean()
                v.isIntegralNumber -> v.toString().toInt()
                v.isNumber -> v.asDouble()
                v.isString -> v.asString()
                else -> error("Campo inválido: $field")
            }
        }
        fun snake(field: String) = field.replace(Regex("[A-Z]")) { "_" + it.value.lowercase() }
        fun add(table: String, node: JsonNode, fields: List<String>, origin: String, extra: Map<String, Any?> = emptyMap(), natural: String = "") {
            val id = uuid(node, "id")
            val values = fields.associate { snake(it) to value(node, it) }.toMutableMap()
            values.putAll(extra)
            values["id"] = id ?: MigrationRules.deterministicId("$table:$natural")
            if (id == null) notes.add("$table: IDs ausentes gerados por UUID v5 DNS sobre tabela e chave natural (período/dimensão).")
            if (values["created_at"] == null || ("updated_at" in values && values["updated_at"] == null))
                notes.add("$table: timestamps desconhecidos preservados como NULL; nenhum timestamp inferido.")
            rows += MigrationRow(table, values, origin, id == null)
        }
        val dates = listOf("createdAt", "updatedAt")
        val launch = listOf("sectorId", "periodId", "createdBy") + dates
        data class Block(val folder: String, val field: String, val dashboardField: String, val table: String, val fields: List<String>, val rename: Map<String, String> = emptyMap())
        val blocks = listOf(
            Block("indicators-compliance", "complianceIndicator", "complianceIndicator", "compliance_indicators", listOf("completeWristband", "patientCommunication", "medicationIdentified", "handHygieneAdherence", "fallRiskAssessment", "pressureInjuryRiskAssessment", "fallRiskAssessmentAdmission", "pressureInjuryRiskAssessmentAdmission")),
            Block("indicators-fall-risk", "fallRisk", "fallRiskAssessment", "fall_risk_assessments", listOf("assessedOnAdmission", "highRisk", "mediumRisk", "lowRisk")),
            Block("indicators-pressure-injury", "pressureInjuryRisk", "pressureInjuryRiskAssessment", "pressure_injury_risk_assessments", listOf("assessedOnAdmission", "veryHigh", "highRisk", "mediumRisk", "lowRisk", "moderateRisk", "notAssessed")),
            Block("notifications-total", "notification", "notificationsTotal", "notification_totals", listOf("totalQuantity")),
            Block("self-notifications", "selfNotification", "selfNotification", "self_notifications", listOf("notificationQuantity", "notificationPercentage")),
            Block("adverse-events", "adverseEvent", "adverseEvent", "adverse_events", listOf("quantityCases", "quantityNotifications")),
            Block("notifications-classification", "notifications", "notificationsByClassification", "notifications_by_classification", listOf("classificationId", "classificationQuantity"), mapOf("classification_quantity" to "quantity")),
            Block("notifications-description", "notifications", "notificationsByDescription", "notifications_by_description", listOf("description", "descriptionQuantity")),
            Block("notifications-professional-category", "notifications", "notificationsByProfessionalCategory", "notifications_by_professional_category", listOf("professionalCategoryId", "professionalQuantity"), mapOf("professional_quantity" to "quantity"))
        )
        fun ignore(table: String, reason: String) {
            ignored[table] = ignored.getOrDefault(table, 0) + 1
            notes.add("$table: ignorados — $reason")
        }
        fun sector(node: JsonNode) = MigrationRules.resolveSector(uuid(node, "sectorId"), text(node, "sectorName"), sectors, aliases)
        fun loadBlock(block: Block, node: JsonNode?, sector: UUID, year: Int, month: Int, origin: String) {
            if (node == null || node.isNull || (node.isArray && node.isEmpty)) { ignore(block.table, "sem lançamento (null/lista vazia)"); return }
            if (node.isArray) { node.forEach { loadBlock(block, it, sector, year, month, origin) }; return }
            val numbers = block.fields.mapNotNull { node[it]?.takeIf { v -> v.isNumber }?.asDouble() }
            if (!MigrationRules.hasData(uuid(node, "id"), numbers)) { ignore(block.table, "zero sem ID: lançamento não distinguível; não carregado (LACUNA)"); return }
            val period = requireNotNull(periods[Triple(sector, year, month)]) { "FK órfã em $origin: competência $sector/$year/$month" }
            uuid(node, "sectorId")?.let { require(it == sector) { "Setor divergente em $origin" } }
            uuid(node, "periodId")?.let { require(it == period) { "Período divergente em $origin" } }
            val extra = mutableMapOf<String, Any?>("sector_id" to sector, "period_id" to period)
            // Os dois campos de admissão de conformidade não constam do histórico contratado.
            if (block.table == "compliance_indicators") { extra["fall_risk_assessment_admission"] = null; extra["pressure_injury_risk_assessment_admission"] = null }
            fun dimension(idField: String, nameField: String, table: String) {
                if (uuid(node, idField) == null) {
                    val name = text(node, nameField) ?: error("Dimensão ausente em $origin")
                    extra[snake(idField)] = rows.singleOrNull { it.table == table && it.values["name"] == name }?.values?.get("id")
                        ?: error("Dimensão não resolvida em $origin: $name")
                }
            }
            if (block.table == "notifications_by_classification") dimension("classificationId", "classificationName", "classifications")
            if (block.table == "notifications_by_professional_category") dimension("professionalCategoryId", "professionalCategoryName", "professional_categories")
            block.rename.forEach { (from, to) -> extra[to] = value(node, block.fields.single { snake(it) == from }) }
            val fields = (launch + block.fields).filter { snake(it) !in block.rename }
            val dimension = extra["classification_id"] ?: uuid(node, "classificationId") ?: extra["professional_category_id"] ?: uuid(node, "professionalCategoryId") ?: text(node, "description")?.trim()?.lowercase(Locale.ROOT).orEmpty()
            add(block.table, node, fields, origin, extra, "$period:$dimension")
        }
        fun files(folder: String): List<Path> {
            val path = directory.resolve("reports/$folder")
            require(Files.isDirectory(path)) { "Diretório obrigatório ausente: $path" }
            return Files.list(path).use { it.filter { f -> f.fileName.toString().endsWith(".json") }.sorted().toList() }
        }
        fun read(): MigrationArchive {
            require(Files.isDirectory(directory)) { "source-dir não é um diretório" }
            for ((file, table) in mapOf("sectors" to "sectors", "classifications" to "classifications", "professional-categories" to "professional_categories")) {
                base(file).forEach { add(table, it, listOf("name", "active") + dates + if (table == "sectors") listOf("createdBy") else emptyList(), "base/$file", natural = text(it, "name").orEmpty()) }
            }
            sectors = rows.filter { it.table == "sectors" }.associate { it.values["id"] as UUID to it.values["name"] as String }
            val periodNodes = base("periods-por-setor")
            periodNodes.forEach { add("periods", it, listOf("sectorId", "month", "year", "status", "active") + dates, "base/periods-por-setor", natural = "${sector(it)}:${it["year"].asInt()}:${it["month"].asInt()}") }
            val grouped = base("periods")
            require(grouped["totalElements"].asInt() == periodNodes.size()) { "Acervo de períodos incompleto" }
            grouped["sectors"].forEach { s -> s["years"].forEach { y -> y["periods"].forEach { p ->
                val match = periodNodes.singleOrNull { it["id"].asString() == p["id"].asString() } ?: error("Período agrupado ausente no acervo completo")
                for (field in listOf("sectorId", "month", "year", "status", "active") + dates) require(value(match, field) == value(p, field)) { "Período contraditório: ${p["id"]} $field" }
            } } }
            periods = rows.filter { it.table == "periods" }.associate { Triple(it.values["sector_id"] as UUID, it.values["year"] as Int, it.values["month"] as Int) to it.values["id"] as UUID }
            base("users").forEach { node ->
                val image = text(node, "profileImageUrl")
                if (image != null) notes.add("users: profileImageUrl externo descartado (NULL); LACUNA: imagens não migradas.")
                add("users", node, listOf("name", "email", "role", "active", "createdBy") + dates, "base/users", mapOf("password_hash" to "!migration-unusable", "profile_image_url" to null), text(node, "email").orEmpty())
            }
            notes.add("Auditoria: nomes de setores e autores são snapshots históricos (V4), preservados mesmo após remoção/renomeação de cadastros.")
            notes.add("users: senha ausente; hash inutilizável. Um ADMIN de nsp.security.bootstrap-users deve redefinir as senhas pela API.")
            notes.add("Tem dado: ID nos relatórios detalhados prova registro, inclusive zero lançado; null/lista vazia é ausência; agregado sem ID exige valor diferente de zero.")
            val coverage = mutableSetOf<Pair<String, Pair<UUID, Int>>>()
            blocks.forEach { block -> files(block.folder).forEach { path ->
                val node = readFile(path); val sector = sector(node); val year = node["year"].asInt()
                require(coverage.add(block.table to (sector to year))) { "Relatório duplicado: $path" }
                val data = requireNotNull(node["data"]) { "Relatório sem data: $path" }
                require(data.properties().map { it.key }.toSet() == (1..12).map { it.toString() }.toSet()) { "Meses incompletos em $path" }
                data.properties().forEach { (key, entry) ->
                    require(entry["month"]?.asInt() == key.toInt()) { "Mês divergente em $path" }
                    require(entry[block.field] != null) { "Bloco ausente em $path: ${block.field}" }
                    loadBlock(block, entry[block.field], sector, year, entry["month"].asInt(), path.toString())
                }
            } }
            // Dashboard é apenas fallback para blocos sem relatório detalhado naquele setor/ano.
            files("dashboard").forEach { path -> readFile(path).forEach { node ->
                val sector = sector(node); val year = node["year"].asInt()
                blocks.filter { it.table to (sector to year) !in coverage }.forEach { block ->
                    node["periods"].forEach { entry -> loadBlock(block, entry[block.dashboardField], sector, year, entry["month"].asInt(), path.toString()) }
                }
            } }
            base("growth-rates")["registros"].forEach { node -> add("notification_growth_rates", node, listOf("sectorId", "year", "growthPercentage", "createdBy") + dates, "base/growth-rates", natural = "${sector(node)}:${node["year"].asInt()}") }
            readFile(directory.resolve("audit-logs/todos.json")).forEach { node -> add("audit_logs", node, listOf("userId", "userEmail", "userName", "periodMonth", "periodYear", "sectorName", "action", "resource", "details", "createdAt"), "audit-logs/todos", natural = node.toString()) }
            rows.addAll(com.nsp.dashboard.surgery.adapter.source.SurgeryMigrationJson.rows(directory, mapper))
            rows.addAll(com.nsp.dashboard.birth.adapter.source.BirthMigrationJson.rows(directory, mapper))
            fun permissions(node: JsonNode) = node.toList().map { p -> listOf("id", "name", "description", "active").associateWith { value(p, it) } }
            return MigrationArchive(rows, permissions(base("permissions")), listOf("ADMIN", "MANAGER").associateWith { permissions(base("role-$it-permissions")["data"]) }, ignored, notes)
        }
    }
}
