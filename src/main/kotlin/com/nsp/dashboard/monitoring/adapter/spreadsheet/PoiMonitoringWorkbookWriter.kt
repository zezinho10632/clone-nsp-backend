package com.nsp.dashboard.monitoring.adapter.spreadsheet

import com.nsp.dashboard.monitoring.usecase.port.MonitoringWorkbookWriterPort
import com.nsp.dashboard.monitoring.usecase.query.*
import org.apache.poi.ss.usermodel.FillPatternType
import org.apache.poi.ss.usermodel.IndexedColors
import org.apache.poi.ss.util.CellRangeAddress
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.LocalDateTime

class PoiMonitoringWorkbookWriter : MonitoringWorkbookWriterPort {
    override fun write(workbook: MonitoringWorkbook): ByteArray = XSSFWorkbook().use { xlsx ->
        val headerStyle = xlsx.createCellStyle().apply {
            setFont(xlsx.createFont().apply { bold = true })
            fillForegroundColor = IndexedColors.PALE_BLUE.index
            fillPattern = FillPatternType.SOLID_FOREGROUND
            wrapText = true
        }
        val formats = mapOf(
            MonitoringWorkbookFormat.DATE to "dd/mm/yyyy",
            MonitoringWorkbookFormat.DATE_TIME to "dd/mm/yyyy hh:mm",
            MonitoringWorkbookFormat.PERCENT to "0.0%",
            MonitoringWorkbookFormat.NUMBER to "0",
        ).mapValues { (_, pattern) -> xlsx.createCellStyle().apply { dataFormat = xlsx.creationHelper.createDataFormat().getFormat(pattern) } }
        workbook.sheets.forEach { model ->
            val sheet = xlsx.createSheet(model.name)
            model.heading.forEachIndexed { index, text ->
                sheet.createRow(index).createCell(0).apply { setCellValue(text); cellStyle = headerStyle }
            }
            val headerIndex = model.heading.size
            val header = sheet.createRow(headerIndex).apply { heightInPoints = 44f }
            model.columns.forEachIndexed { index, column ->
                header.createCell(index).apply { setCellValue(column.label); cellStyle = headerStyle }
                sheet.setColumnWidth(index, column.width.coerceIn(10, 80) * 256)
            }
            model.rows.forEachIndexed { rowIndex, values ->
                require(values.size == model.columns.size) { "Linha incompatível com as colunas de ${model.name}" }
                val row = sheet.createRow(headerIndex + 1 + rowIndex)
                values.forEachIndexed { columnIndex, value ->
                    val cell = row.createCell(columnIndex)
                    when (value) {
                        null -> Unit
                        is LocalDate -> cell.setCellValue(value.atStartOfDay())
                        is LocalDateTime -> cell.setCellValue(value)
                        is Number -> cell.setCellValue(value.toDouble())
                        else -> cell.setCellValue(value.toString())
                    }
                    formats[model.columns[columnIndex].format]?.let { cell.cellStyle = it }
                }
            }
            // No resumo, mantém também título e autoria visíveis junto ao cabeçalho.
            sheet.createFreezePane(0, headerIndex + 1)
            sheet.setAutoFilter(CellRangeAddress(headerIndex, sheet.lastRowNum, 0, model.columns.lastIndex))
        }
        ByteArrayOutputStream().use { output -> xlsx.write(output); output.toByteArray() }
    }
}
