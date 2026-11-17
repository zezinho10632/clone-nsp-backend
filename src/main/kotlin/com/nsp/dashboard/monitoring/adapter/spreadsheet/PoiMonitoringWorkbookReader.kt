package com.nsp.dashboard.monitoring.adapter.spreadsheet

import com.nsp.dashboard.shared.spreadsheet.CompactWorkbook
import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.port.MonitoringWorkbookReaderPort
import com.nsp.dashboard.shared.domain.ValidationException
import org.apache.poi.ss.usermodel.*
import java.math.BigDecimal

/** Lê o .xlsx do tablet como texto visível; células de data viram data e erros de fórmula viram "#ERRO". */
class PoiMonitoringWorkbookReader : MonitoringWorkbookReaderPort {
    override fun read(bytes: ByteArray): List<ImportSheet> = try {
        CompactWorkbook.read(bytes) { workbook ->
            val evaluator = workbook.creationHelper.createFormulaEvaluator()
            workbook.map { sheet ->
                ImportSheet(sheet.sheetName, sheet.map { row ->
                    ImportRow(row.rowNum + 1, (0 until row.lastCellNum.coerceAtLeast(0).toInt()).map { index -> row.getCell(index)?.let { cell(it, evaluator) } })
                })
            }
        }
    } catch (ex: Exception) { throw ValidationException("file", "Não foi possível abrir a planilha; envie o arquivo .xlsx original") }

    private fun cell(cell: Cell, evaluator: FormulaEvaluator): ImportCell? {
        val type = if (cell.cellType == CellType.FORMULA) runCatching { evaluator.evaluateFormulaCell(cell) }.getOrDefault(CellType.ERROR) else cell.cellType
        return when (type) {
            CellType.NUMERIC -> if (DateUtil.isCellDateFormatted(cell)) ImportCell(cell.localDateTimeCellValue.toLocalDate().toString(), cell.localDateTimeCellValue.toLocalDate())
                else ImportCell(BigDecimal.valueOf(cell.numericCellValue).stripTrailingZeros().toPlainString())
            CellType.STRING -> ImportCell(cell.stringCellValue)
            CellType.BOOLEAN -> ImportCell(if (cell.booleanCellValue) "SIM" else "NÃO")
            CellType.ERROR -> ImportCell("#ERRO")
            else -> null
        }
    }
}
