package com.nsp.dashboard.files.adapter.spreadsheet

import com.nsp.dashboard.files.domain.*
import com.nsp.dashboard.files.usecase.port.*
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.springframework.stereotype.Component

@Component
class PoiSpreadsheetReader : SpreadsheetReaderPort {
    override fun read(bytes: ByteArray): SpreadsheetCells = try {
        XSSFWorkbook(bytes.inputStream()).use { workbook ->
            val evaluator = workbook.creationHelper.createFormulaEvaluator()
            val rowNumbers = workbook.associate { sheet -> sheet.sheetName to sheet.map { it.rowNum + 1 } }
            SpreadsheetCells(workbook.associate { sheet -> sheet.sheetName to sheet.map { row ->
                (0 until row.lastCellNum.coerceAtLeast(0).toInt()).map { index ->
                    val cell = row.getCell(index)
                    if (cell == null) "" else when (cell.cellType) {
                        CellType.NUMERIC -> cell.numericCellValue.toString()
                        CellType.STRING -> cell.stringCellValue
                        CellType.BLANK -> ""
                        CellType.FORMULA -> evaluator.evaluate(cell).let { result -> when (result.cellType) {
                            CellType.NUMERIC -> result.numberValue.toString()
                            CellType.STRING -> result.stringValue
                            CellType.BLANK -> ""
                            else -> throw SpreadsheetValidationException("file", "A planilha contém fórmula inválida") // não observado
                        } }
                        else -> throw SpreadsheetValidationException("file", "A planilha contém célula inválida") // não observado
                    }
                }
            } }, rowNumbers)
        }
    } catch (ex: SpreadsheetValidationException) { throw ex }
      catch (ex: Exception) { throw SpreadsheetBadRequest() }
}
