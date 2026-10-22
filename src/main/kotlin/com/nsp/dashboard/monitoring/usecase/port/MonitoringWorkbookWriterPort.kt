package com.nsp.dashboard.monitoring.usecase.port

import com.nsp.dashboard.monitoring.usecase.query.MonitoringWorkbook

interface MonitoringWorkbookWriterPort {
    fun write(workbook: MonitoringWorkbook): ByteArray
}
