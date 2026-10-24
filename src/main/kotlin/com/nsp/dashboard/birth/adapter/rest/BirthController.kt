package com.nsp.dashboard.birth.adapter.rest

import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.ApiResponse
import com.nsp.dashboard.birth.adapter.rest.request.SaveBirthChecklistRequest
import com.nsp.dashboard.birth.domain.BirthFilter
import com.nsp.dashboard.birth.usecase.command.*
import com.nsp.dashboard.birth.usecase.query.*
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/birth")
class BirthController(private val catalog: GetBirthCatalogQuery, private val list: ListBirthChecklistsQuery,
    private val get: GetBirthChecklistQuery, private val save: SaveBirthChecklistUseCase, private val stats: GetBirthStatsQuery,
    private val export: ExportBirthMonthUseCase) {
    @GetMapping("/catalog") @RequiresPermission("BIRTH_CHECKLIST")
    fun catalog() = ApiResponse.ok(BirthMapper.catalog(catalog.execute()))
    @GetMapping("/checklists") @RequiresPermission("BIRTH_CHECKLIST")
    fun list(@RequestParam(required = false) from: String?, @RequestParam(required = false) to: String?) =
        ApiResponse.ok(list.execute(BirthFilter(from,to)).map(BirthMapper::summary))
    @GetMapping("/checklists/{id}") @RequiresPermission("BIRTH_CHECKLIST")
    fun get(@PathVariable id: String) = ApiResponse.ok(BirthMapper.detail(get.execute(id)))
    @PostMapping("/checklists") @RequiresPermission("BIRTH_CHECKLIST") @ResponseStatus(HttpStatus.CREATED)
    fun create(@RequestBody(required = false) request: SaveBirthChecklistRequest?) = ApiResponse.ok(BirthMapper.detail(save.execute(null,BirthMapper.input(request))))
    @PutMapping("/checklists/{id}") @RequiresPermission("BIRTH_CHECKLIST")
    fun update(@PathVariable id: String, @RequestBody(required = false) request: SaveBirthChecklistRequest?) = ApiResponse.ok(BirthMapper.detail(save.execute(id,BirthMapper.input(request))))
    @GetMapping("/stats") @RequiresPermission("BIRTH_CENTRAL_VIEW")
    fun stats(@RequestParam(required = false) from: String?, @RequestParam(required = false) to: String?, @RequestParam(required = false) responsible: String?) =
        ApiResponse.ok(BirthMapper.stats(stats.execute(BirthFilter(from,to,responsible))))
    @GetMapping("/export") @RequiresPermission("BIRTH_CENTRAL_VIEW") @io.swagger.v3.oas.annotations.Operation(operationId = "birthExport")
    fun export(@RequestParam competence: String): org.springframework.http.ResponseEntity<ByteArray> = org.springframework.http.ResponseEntity.ok()
        .contentType(org.springframework.http.MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"parto-seguro-$competence.xlsx\"")
        .body(export.execute(competence))
}
