package com.nsp.dashboard.surgery.usecase.port

import com.nsp.dashboard.surgery.domain.SurgeryChecklist

data class SurgeryImportIssue(val row: Int, val message: String)
data class SurgeryWorkbook(val rows: List<SurgeryChecklist>, val issues: List<SurgeryImportIssue>)
interface SurgeryWorkbookReaderPort { fun read(bytes: ByteArray, fileName: String): SurgeryWorkbook }
