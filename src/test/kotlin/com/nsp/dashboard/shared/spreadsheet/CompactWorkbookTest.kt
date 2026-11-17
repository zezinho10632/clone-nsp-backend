package com.nsp.dashboard.shared.spreadsheet

import com.nsp.dashboard.files.adapter.spreadsheet.PoiSpreadsheetReader
import com.nsp.dashboard.monitoring.adapter.spreadsheet.PoiMonitoringWorkbookReader
import org.apache.poi.hssf.usermodel.HSSFWorkbook
import org.apache.poi.ss.usermodel.*
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import kotlin.test.*

class CompactWorkbookTest {
    private fun bytes(book: Workbook) = book.use { ByteArrayOutputStream().also(book::write).toByteArray() }

    @Test fun `conserva cabecalho largura lacunas datas texto unicode booleanos e erros`() {
        val book = XSSFWorkbook()
        val sheet = book.createSheet("META 01")
        val style = book.createCellStyle().also { it.dataFormat = book.createDataFormat().getFormat("dd/mm/yyyy") }
        sheet.createRow(0).also { row ->
            row.createCell(0).setCellValue("UNIDADE")
            row.createCell(4).cellStyle = style // Cabeçalho vazio continua ocupando a coluna E.
        }
        sheet.createRow(1).createCell(0) // Lacuna antes dos dados.
        sheet.createRow(7).also { row ->
            row.createCell(0).setCellValue("Fictício < & > \" ç")
            row.createCell(2).also { it.setCellValue(LocalDate.of(2026,11,17)); it.cellStyle = style }
            row.createCell(3).setCellValue(true)
            row.createCell(4).setCellErrorValue(FormulaError.DIV0.code)
            // OOXML permite tipo explícito ou <v/> sem texto: o POI lê false/0, não BLANK.
            row.createCell(5).ctCell.t = org.openxmlformats.schemas.spreadsheetml.x2006.main.STCellType.B
            row.createCell(6).ctCell.v = ""
            row.createCell(59).cellStyle = style
        }
        for (i in 8..1000) sheet.createRow(i).also { row -> (0..59).forEach { row.createCell(it).cellStyle = style } }
        val source = bytes(book)
        CompactWorkbook.read(source) { compact ->
            val result = compact.getSheetAt(0)
            assertEquals(7, result.lastRowNum)
            assertEquals(5, result.getRow(0).lastCellNum.toInt())
            assertNotNull(result.getRow(1))
            assertNull(result.getRow(2))
            assertEquals(60, result.getRow(7).lastCellNum.toInt())
            assertNull(result.getRow(7).getCell(1))
            assertEquals("Fictício < & > \" ç", result.getRow(7).getCell(0).stringCellValue)
            assertEquals(LocalDate.of(2026,11,17), result.getRow(7).getCell(2).localDateTimeCellValue.toLocalDate())
            assertTrue(DateUtil.isCellDateFormatted(result.getRow(7).getCell(2)))
        }
        val rows = PoiMonitoringWorkbookReader().read(source).single().rows
        assertEquals(listOf(1,2,8), rows.map { it.number })
        assertEquals("2026-11-17", rows.last().cells[2]?.text)
        assertEquals("SIM", rows.last().cells[3]?.text)
        assertEquals("#ERRO", rows.last().cells[4]?.text)
        assertEquals("NÃO", rows.last().cells[5]?.text)
        assertEquals("0", rows.last().cells[6]?.text)
    }

    @Test fun `formulas conservam workbook original estilos e recalculo entre abas`() {
        val book = XSSFWorkbook()
        val sheet = book.createSheet("META 01")
        sheet.createRow(0).createCell(0).cellFormula = "'Auxiliar'!A1+1"
        sheet.createRow(1).createCell(0).cellFormula = "1/0"
        sheet.createRow(2).createCell(0).cellFormula = "CELL(\"format\",Auxiliar!C1001)"
        val auxiliary = book.createSheet("Auxiliar")
        auxiliary.createRow(0).createCell(0).setCellValue(41.0)
        val style = book.createCellStyle().also { it.dataFormat = 14 }
        auxiliary.createRow(1000).also { it.createCell(2).cellStyle = style; it.createCell(20) }
        val source = bytes(book)
        CompactWorkbook.read(source) { original ->
            assertEquals(1000, original.getSheetAt(1).lastRowNum)
            assertEquals(style.dataFormat, original.getSheetAt(1).getRow(1000).getCell(2).cellStyle.dataFormat)
            assertEquals(CellType.FORMULA, original.getSheetAt(0).getRow(0).getCell(0).cellType)
        }
        val rows = PoiMonitoringWorkbookReader().read(source).first().rows
        assertEquals("42", rows[0].cells[0]?.text)
        assertEquals("#ERRO", rows[1].cells[0]?.text)
        val valid = XSSFWorkbook().also { it.createSheet("METAS").createRow(0).createCell(0).cellFormula = "40+2" }
        assertEquals("42.0", PoiSpreadsheetReader().read(bytes(valid)).sheets.getValue("METAS")[0][0])
    }

    @Test fun `nao remove linhas com dados a direita apos lacunas nem altera numeros de origem`() {
        val source = bytes(XSSFWorkbook().also { book ->
            val s = book.createSheet("NOTIFICACOES")
            s.createRow(0).createCell(0).setCellValue("SETOR NOTIFICADOR")
            s.createRow(8).createCell(0).setCellValue("Unidade Fictícia")
            s.createRow(999).createCell(59).setCellValue("Resumo fictício")
            s.createRow(1000).createCell(59)
        })
        val cells = PoiSpreadsheetReader().read(source)
        assertEquals(listOf(1,9,1000), cells.rowNumbers.getValue("NOTIFICACOES"))
        assertEquals("Resumo fictício", cells.sheets.getValue("NOTIFICACOES").last()[59])
    }

    @Test fun `preserva abas vazias primeiras duas linhas e formato legado aceito pelo WorkbookFactory`() {
        val source = bytes(XSSFWorkbook().also { book ->
            book.createSheet("Vazia")
            book.createSheet("Cabeçalho vazio").createRow(0).createCell(59)
        })
        CompactWorkbook.read(source) { book ->
            assertEquals(2, book.numberOfSheets)
            assertNull(book.getSheetAt(0).getRow(0))
            assertEquals(60, book.getSheetAt(1).getRow(0).lastCellNum.toInt())
        }
        val legacy = bytes(HSSFWorkbook().also { it.createSheet("Legado").createRow(0).createCell(0).setCellValue("Fictício") })
        CompactWorkbook.read(legacy, allowLegacy = true) { assertEquals("Fictício", it.getSheetAt(0).getRow(0).getCell(0).stringCellValue) }
    }


    @Test fun `compacta tambem formulas de resumo preservando diferenca entre string vazia e celula vazia`() {
        val book = org.apache.poi.xssf.streaming.SXSSFWorkbook(20)
        val sheet = book.createSheet("METAS")
        sheet.createRow(0).also { row ->
            row.createCell(0).cellFormula = "COUNTA(B2:B1001)"
            row.createCell(1).cellFormula = "COUNTBLANK(B2:B1001)"
            row.createCell(2).cellFormula = "SUM(C2:C1001)"
        }
        sheet.createRow(1).also { it.createCell(1).setCellValue(""); it.createCell(2).setCellValue(42.0) }
        for (i in 2..1000) sheet.createRow(i).also { row -> (0..59).forEach { row.createCell(it) } }
        val source = bytes(book)
        CompactWorkbook.read(source) { compact ->
            assertEquals(1, compact.getSheetAt(0).lastRowNum)
            assertEquals(CellType.STRING, compact.getSheetAt(0).getRow(1).getCell(1).cellType)
        }
        val values = PoiSpreadsheetReader().read(source).sheets.getValue("METAS").first()
        assertEquals(listOf("1.0", "1000.0", "42.0"), values)
    }

    @Test fun `CELL em nome definido conserva estilos das celulas vazias`() {
        val book = XSSFWorkbook()
        val sheet = book.createSheet("METAS")
        val style = book.createCellStyle().also { it.dataFormat = 14 }
        sheet.createRow(1000).also { it.createCell(2).cellStyle = style; it.createCell(59) }
        book.createName().also { it.nameName = "EstiloFicticio"; it.refersToFormula = "CELL(\"format\",METAS!C1001)" }
        sheet.createRow(0).createCell(0).cellFormula = "EstiloFicticio"
        CompactWorkbook.read(bytes(book)) { original ->
            assertEquals(style.dataFormat, original.getSheetAt(0).getRow(1000).getCell(2).cellStyle.dataFormat)
        }
    }

    @Test fun `fecha workbook mesmo quando consumidor falha e recusa arquivo invalido`() {
        val source = bytes(XSSFWorkbook().also { it.createSheet("Fictícia") })
        var opened: org.apache.poi.openxml4j.opc.OPCPackage? = null
        assertFailsWith<IllegalStateException> {
            CompactWorkbook.read(source) { opened = (it as XSSFWorkbook).`package`; error("Falha fictícia") }
        }
        assertTrue(opened!!.isClosed)
        assertFails { CompactWorkbook.read(byteArrayOf(1,2,3)) {} }
    }
}
