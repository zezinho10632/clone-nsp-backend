package com.nsp.dashboard.birth.adapter.rest

import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.ApiResponse
import com.nsp.dashboard.birth.adapter.rest.request.SaveBirthChecklistRequest
import com.nsp.dashboard.birth.domain.BirthFilter
import com.nsp.dashboard.birth.usecase.command.SaveBirthChecklistUseCase
import com.nsp.dashboard.birth.usecase.query.*
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/birth")
class BirthController(private val catalog: GetBirthCatalogQuery, private val list: ListBirthChecklistsQuery,
    private val get: GetBirthChecklistQuery, private val save: SaveBirthChecklistUseCase, private val stats: GetBirthStatsQuery) {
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
}
