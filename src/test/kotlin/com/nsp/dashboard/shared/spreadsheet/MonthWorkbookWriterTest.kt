package com.nsp.dashboard.shared.spreadsheet

import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.*

class MonthWorkbookWriterTest {
    @Test fun `escreve titulo cabecalho e celulas com formato`() {
        val bytes = MonthWorkbookWriter().write(listOf(SheetModel("Aba: com/nome [inválido] e muito comprida demais", listOf(SheetColumn("Unidade"),
            SheetColumn("Quantidade", CellFormat.NUMBER), SheetColumn("Conformidade", CellFormat.PERCENT), SheetColumn("Data", CellFormat.DATE)),
            listOf(listOf("Unidade Fictícia", 7, 0.85, LocalDate.of(2030, 1, 2)), listOf("Outra", null, null, null)), listOf("Título"))))
        XSSFWorkbook(bytes.inputStream()).use { xlsx ->
            val sheet = xlsx.getSheetAt(0)
            assertTrue(sheet.sheetName.length <= 31); assertFalse(sheet.sheetName.contains(':') || sheet.sheetName.contains('/'))
            assertEquals("Título", sheet.getRow(0).getCell(0).stringCellValue)
            assertEquals("Conformidade", sheet.getRow(1).getCell(2).stringCellValue)
            assertEquals(7.0, sheet.getRow(2).getCell(1).numericCellValue)
            assertEquals("0.0%", sheet.getRow(2).getCell(2).cellStyle.dataFormatString)
            assertEquals(3, sheet.lastRowNum)
        }
    }
    @Test fun `mes por extenso e competencia invalida`() {
        assertEquals("Setembro de 2026", MonthNames.title(YearMonth.of(2026, 9)))
        assertNull(MonthNames.parse("2026-13")); assertNull(MonthNames.parse("set/2026"))
    }
}
