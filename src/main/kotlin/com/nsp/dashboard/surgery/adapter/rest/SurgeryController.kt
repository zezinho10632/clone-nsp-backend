package com.nsp.dashboard.surgery.adapter.rest

import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.ApiResponse
import com.nsp.dashboard.surgery.adapter.rest.request.SaveSurgeryChecklistRequest
import com.nsp.dashboard.surgery.domain.SurgeryFilter
import com.nsp.dashboard.surgery.usecase.command.*
import com.nsp.dashboard.surgery.usecase.query.*
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/surgery")
class SurgeryController(private val catalog: GetSurgeryCatalogQuery, private val list: ListSurgeryChecklistsQuery,
    private val get: GetSurgeryChecklistQuery, private val save: SaveSurgeryChecklistUseCase, private val stats: GetSurgeryStatsQuery,
    private val export: ExportSurgeryMonthUseCase, private val delete: DeleteSurgeryChecklistUseCase) {
    @GetMapping("/catalog") @RequiresPermission("SURGERY_CHECKLIST")
    fun catalog() = ApiResponse.ok(SurgeryMapper.catalog(catalog.execute()))
    @GetMapping("/checklists") @RequiresPermission("SURGERY_CHECKLIST")
    fun list(@RequestParam(required = false) from: String?, @RequestParam(required = false) to: String?, @RequestParam(required = false) sector: String?) =
        ApiResponse.ok(list.execute(SurgeryFilter(from,to,sector)).map(SurgeryMapper::summary))
    @GetMapping("/checklists/{id}") @RequiresPermission("SURGERY_CHECKLIST")
    fun get(@PathVariable id: String) = ApiResponse.ok(SurgeryMapper.detail(get.execute(id)))
    @PostMapping("/checklists") @RequiresPermission("SURGERY_CHECKLIST") @ResponseStatus(HttpStatus.CREATED)
    fun create(@RequestBody request: SaveSurgeryChecklistRequest) = ApiResponse.ok(SurgeryMapper.detail(save.execute(null,SurgeryMapper.input(request))))
    @PutMapping("/checklists/{id}") @RequiresPermission("SURGERY_CHECKLIST")
    fun update(@PathVariable id: String, @RequestBody request: SaveSurgeryChecklistRequest) = ApiResponse.ok(SurgeryMapper.detail(save.execute(id,SurgeryMapper.input(request))))
    @DeleteMapping("/checklists/{id}") @RequiresPermission("SURGERY_MONTH_DELETE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "surgeryChecklistDelete", summary = "Apagar um checklist só (administrador)", description = "Guarda uma cópia antes de apagar. Mês fechado → 409 PERIOD_CLOSED; inexistente → 404.")
    fun delete(@PathVariable id: String) = ApiResponse.ok(SurgeryImportMapper.checklistDeleted(delete.execute(id)),"Checklist apagado")
    @GetMapping("/stats") @RequiresPermission("SURGERY_CENTRAL_VIEW")
    fun stats(@RequestParam(required = false) from: String?, @RequestParam(required = false) to: String?, @RequestParam(required = false) sector: String?, @RequestParam(required = false) unit: String?) =
        ApiResponse.ok(SurgeryMapper.stats(stats.execute(SurgeryFilter(from,to,sector,unit))))
    @GetMapping("/export") @RequiresPermission("SURGERY_CENTRAL_VIEW") @io.swagger.v3.oas.annotations.Operation(operationId = "surgeryExport")
    fun export(@RequestParam competence: String): org.springframework.http.ResponseEntity<ByteArray> = org.springframework.http.ResponseEntity.ok()
        .contentType(org.springframework.http.MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"cirurgia-segura-$competence.xlsx\"")
        .body(export.execute(competence))
}
