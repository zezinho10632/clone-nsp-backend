package com.nsp.dashboard.birth.usecase.port

import com.nsp.dashboard.birth.domain.BirthChecklist

data class BirthImportIssue(val row: Int, val message: String)
data class BirthWorkbook(val rows: List<BirthChecklist>, val issues: List<BirthImportIssue>)
interface BirthWorkbookReaderPort { fun read(bytes: ByteArray, fileName: String): BirthWorkbook }
