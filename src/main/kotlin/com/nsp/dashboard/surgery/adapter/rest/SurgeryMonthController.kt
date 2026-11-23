package com.nsp.dashboard.surgery.adapter.rest

import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.ApiResponse
import com.nsp.dashboard.surgery.adapter.rest.response.*
import com.nsp.dashboard.surgery.usecase.command.DeleteSurgeryMonthUseCase
import com.nsp.dashboard.surgery.usecase.query.CheckSurgeryMonthDeletionQuery
import io.swagger.v3.oas.annotations.Operation
import org.springframework.web.bind.annotation.*

/** Apagar um mês da Cirurgia Segura pela tela (só administrador, V36). */
@RestController
@RequestMapping("/surgery/months")
class SurgeryMonthController(private val check: CheckSurgeryMonthDeletionQuery, private val delete: DeleteSurgeryMonthUseCase) {
    @GetMapping("/{competence}/delete-check") @RequiresPermission("SURGERY_MONTH_DELETE")
    @Operation(operationId = "surgeryMonthDeleteCheck", summary = "Quantos checklists o apagar mês levaria (mesma regra da Central)")
    fun check(@PathVariable competence: String, @RequestParam(required = false) sector: String?): ApiResponse<SurgeryMonthDeleteCheckResponse> =
        ApiResponse.ok(SurgeryImportMapper.monthCheck(check.execute(competence,sector)))
    @DeleteMapping("/{competence}") @RequiresPermission("SURGERY_MONTH_DELETE")
    @Operation(operationId = "surgeryMonthDelete", summary = "Apagar os checklists do mês", description = "`confirm` tem de ser o mês por extenso, como o `delete-check` devolve (\"outubro de 2026\"; sem diferenciar maiúsculas, acentos e espaços a mais). O formato AAAA-MM continua aceito. Guarda uma cópia antes de apagar.")
    fun delete(@PathVariable competence: String, @RequestParam(required = false) sector: String?, @RequestParam(required = false) confirm: String?): ApiResponse<SurgeryMonthDeleteResponse> =
        ApiResponse.ok(SurgeryImportMapper.monthDeleted(delete.execute(competence,sector,confirm)),"Mês apagado")
}
