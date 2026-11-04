package com.nsp.dashboard.surgery.adapter.rest

import com.nsp.dashboard.shared.web.ApiResponse
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.surgery.usecase.command.*
import com.nsp.dashboard.surgery.adapter.rest.response.*
import org.springframework.http.MediaType
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile

@RestController
@RequestMapping("/surgery/import")
class SurgeryImportController(private val importer: ImportSurgeryWorkbookUseCase) {
    @PostMapping("/preview", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @PreAuthorize("hasAnyAuthority('SURGERY_CENTRAL_VIEW','MONITORING_DISTRIBUTION_MANAGE')")
    fun preview(@RequestPart("file") file: MultipartFile, @RequestParam("sector", required = false) sector: String?) = run(file,true,sector)
    @PostMapping("/check", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @PreAuthorize("hasAnyAuthority('SURGERY_CENTRAL_VIEW','MONITORING_DISTRIBUTION_MANAGE')")
    fun check(@RequestPart("file") file: MultipartFile, @RequestParam("sector", required = false) sector: String?) = run(file,true,sector)
    @PostMapping(consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @PreAuthorize("hasAnyAuthority('SURGERY_CENTRAL_VIEW','MONITORING_DISTRIBUTION_MANAGE')")
    fun load(@RequestPart("file") file: MultipartFile, @RequestParam("sector", required = false) sector: String?) = run(file,false,sector)
    private fun run(file: MultipartFile, dry: Boolean, sector: String?): ApiResponse<SurgeryImportResponse> {
        if (file.isEmpty || file.originalFilename?.endsWith(".xlsx",true) != true) throw ValidationException("file","Envie a planilha .xlsx")
        val result = importer.execute(file.bytes,file.originalFilename.orEmpty(),dry,sector)
        val body = SurgeryImportResponse(result.months.map { SurgeryImportMonthResponse(it.competence,it.created,it.updated,it.unchanged,it.skipped) },
            result.issues.map { SurgeryImportIssueResponse(it.row,it.message) },
            result.sectors.map { SurgeryImportSectorResponse(it.sector,it.label,it.rows) })
        return if (dry) ApiResponse.ok(body) else ApiResponse.ok(body,"Planilha carregada")
    }
}
