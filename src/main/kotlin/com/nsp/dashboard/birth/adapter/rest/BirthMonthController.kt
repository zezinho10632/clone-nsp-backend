package com.nsp.dashboard.birth.adapter.rest

import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.ApiResponse
import com.nsp.dashboard.birth.adapter.rest.response.*
import com.nsp.dashboard.birth.usecase.command.DeleteBirthMonthUseCase
import com.nsp.dashboard.birth.usecase.query.CheckBirthMonthDeletionQuery
import io.swagger.v3.oas.annotations.Operation
import org.springframework.web.bind.annotation.*

/** Apagar um mês do Parto Seguro pela tela (só administrador, V36). */
@RestController
@RequestMapping("/birth/months")
class BirthMonthController(private val check: CheckBirthMonthDeletionQuery, private val delete: DeleteBirthMonthUseCase) {
    @GetMapping("/{competence}/delete-check") @RequiresPermission("BIRTH_MONTH_DELETE")
    @Operation(operationId = "birthMonthDeleteCheck", summary = "Quantos checklists o apagar mês levaria (mesma regra da Central)")
    fun check(@PathVariable competence: String): ApiResponse<BirthMonthDeleteCheckResponse> =
        ApiResponse.ok(BirthImportMapper.monthCheck(check.execute(competence)))
    @DeleteMapping("/{competence}") @RequiresPermission("BIRTH_MONTH_DELETE")
    @Operation(operationId = "birthMonthDelete", summary = "Apagar os checklists do mês", description = "`confirm` tem de ser o mês por extenso, como o `delete-check` devolve (\"outubro de 2026\"; sem diferenciar maiúsculas, acentos e espaços a mais). O formato AAAA-MM continua aceito. Guarda uma cópia antes de apagar.")
    fun delete(@PathVariable competence: String, @RequestParam(required = false) confirm: String?): ApiResponse<BirthMonthDeleteResponse> =
        ApiResponse.ok(BirthImportMapper.monthDeleted(delete.execute(competence,confirm)),"Mês apagado")
}
