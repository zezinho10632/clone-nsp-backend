package com.nsp.dashboard.files.usecase.port

import com.nsp.dashboard.files.domain.SpreadsheetCells

interface SpreadsheetReaderPort { fun read(bytes: ByteArray): SpreadsheetCells }
interface SectorAliasesPort { fun aliases(): Map<String, String> }
