package com.nsp.dashboard.shared.spreadsheet

import org.apache.poi.ss.usermodel.FillPatternType
import org.apache.poi.ss.usermodel.IndexedColors
import org.apache.poi.ss.util.CellRangeAddress
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.springframework.stereotype.Component
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Planilha "do mês" sem regra de negócio: abas, colunas e linhas já prontas. Percentuais são frações (0 a 1). */
enum class CellFormat { TEXT, NUMBER, DECIMAL, DATE, DATE_TIME, PERCENT }
data class SheetColumn(val label: String, val format: CellFormat = CellFormat.TEXT, val width: Int = 24)
data class SheetModel(val name: String, val columns: List<SheetColumn>, val rows: List<List<Any?>>, val heading: List<String> = emptyList())

object MonthNames {
    private val title = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", Locale.forLanguageTag("pt-BR"))
    fun parse(competence: String): YearMonth? = runCatching { YearMonth.parse(competence) }.getOrNull()
    fun title(month: YearMonth): String = month.format(title).replaceFirstChar { it.uppercase() }
    /** Nome de aba válido no Excel: até 31 caracteres e sem `[]:*?/\`. */
    fun sheet(name: String) = name.replace(Regex("[\\[\\]:*?/\\\\]"), " ").take(31)
}

@Component
class MonthWorkbookWriter {
    fun write(sheets: List<SheetModel>): ByteArray = XSSFWorkbook().use { xlsx ->
        val headerStyle = xlsx.createCellStyle().apply {
            setFont(xlsx.createFont().apply { bold = true })
            fillForegroundColor = IndexedColors.PALE_BLUE.index
            fillPattern = FillPatternType.SOLID_FOREGROUND
            wrapText = true
        }
        val formats = mapOf(
            CellFormat.DATE to "dd/mm/yyyy", CellFormat.DATE_TIME to "dd/mm/yyyy hh:mm",
            CellFormat.PERCENT to "0.0%", CellFormat.NUMBER to "0", CellFormat.DECIMAL to "0.0#",
        ).mapValues { (_, pattern) -> xlsx.createCellStyle().apply { dataFormat = xlsx.creationHelper.createDataFormat().getFormat(pattern) } }
        sheets.forEach { model ->
            val sheet = xlsx.createSheet(MonthNames.sheet(model.name))
            model.heading.forEachIndexed { index, text -> sheet.createRow(index).createCell(0).apply { setCellValue(text); cellStyle = headerStyle } }
            val headerIndex = model.heading.size
            val header = sheet.createRow(headerIndex).apply { heightInPoints = 44f }
            model.columns.forEachIndexed { index, column ->
                header.createCell(index).apply { setCellValue(column.label); cellStyle = headerStyle }
                sheet.setColumnWidth(index, column.width.coerceIn(8, 80) * 256)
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
                    if (value != null) formats[model.columns[columnIndex].format]?.let { cell.cellStyle = it }
                }
            }
            sheet.createFreezePane(0, headerIndex + 1)
            if (model.columns.isNotEmpty()) sheet.setAutoFilter(CellRangeAddress(headerIndex, maxOf(headerIndex, sheet.lastRowNum), 0, model.columns.lastIndex))
        }
        ByteArrayOutputStream().use { output -> xlsx.write(output); output.toByteArray() }
    }
}
