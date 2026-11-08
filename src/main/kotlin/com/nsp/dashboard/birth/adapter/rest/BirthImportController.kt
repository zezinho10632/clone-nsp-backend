package com.nsp.dashboard.birth.adapter.rest

import com.nsp.dashboard.birth.adapter.rest.response.*
import com.nsp.dashboard.birth.usecase.command.ImportBirthWorkbookUseCase
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.shared.web.ApiResponse
import org.springframework.http.MediaType
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile

@RestController
@RequestMapping("/birth/import")
class BirthImportController(private val importer: ImportBirthWorkbookUseCase) {
    @PostMapping("/preview", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @PreAuthorize("hasAnyAuthority('BIRTH_CENTRAL_VIEW','MONITORING_DISTRIBUTION_MANAGE')")
    @io.swagger.v3.oas.annotations.Operation(operationId = "birthImportPreview")
    fun preview(@RequestPart("file") file: MultipartFile) = run(file,true)
    @PostMapping("/check", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @PreAuthorize("hasAnyAuthority('BIRTH_CENTRAL_VIEW','MONITORING_DISTRIBUTION_MANAGE')")
    @io.swagger.v3.oas.annotations.Operation(operationId = "birthImportCheck")
    fun check(@RequestPart("file") file: MultipartFile) = run(file,true)
    @PostMapping(consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @PreAuthorize("hasAnyAuthority('BIRTH_CENTRAL_VIEW','MONITORING_DISTRIBUTION_MANAGE')")
    @io.swagger.v3.oas.annotations.Operation(operationId = "birthImportLoad")
    fun load(@RequestPart("file") file: MultipartFile) = run(file,false)
    private fun run(file: MultipartFile, dry: Boolean): ApiResponse<BirthImportResponse> {
        if (file.isEmpty || file.originalFilename?.endsWith(".xlsx",true) != true) throw ValidationException("file","Envie a planilha .xlsx")
        val result = importer.execute(file.bytes,file.originalFilename.orEmpty(),dry)
        val body = BirthImportResponse(result.months.map { BirthImportMonthResponse(it.competence,it.created,it.updated,it.unchanged,it.skipped) },
            result.issues.map { BirthImportIssueResponse(it.row,it.message) })
        return if (dry) ApiResponse.ok(body) else ApiResponse.ok(body,"Planilha carregada")
    }
}
