package com.nsp.dashboard.shared.spreadsheet

import org.apache.poi.openxml4j.opc.OPCPackage
import org.apache.poi.openxml4j.opc.PackageAccess
import org.apache.poi.openxml4j.util.ZipSecureFile
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.ss.usermodel.WorkbookFactory
import org.apache.poi.ss.usermodel.Workbook
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.InputStream
import java.io.OutputStream
import java.io.StringWriter
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.xml.stream.XMLInputFactory
import javax.xml.stream.XMLOutputFactory
import javax.xml.stream.XMLStreamConstants.*
import javax.xml.stream.XMLStreamReader
import javax.xml.stream.XMLStreamWriter

/**
 * Compacta em fluxo as células vazias de XLSX antes do DOM do POI. Guarda apenas uma célula XML por vez;
 * o ZIP de entrada e o compacto ficam em disco, sem outra cópia do upload em byte array.
 * Conserva linhas, posições e largura (última célula), inclusive nos cabeçalhos e em lacunas internas.
 * Fórmulas continuam sendo avaliadas pelo POI; CELL (inclusive em nomes definidos) usa o original,
 * pois pode consultar estilos de células vazias.
 */
object CompactWorkbook {
    fun <T> read(bytes: ByteArray, allowLegacy: Boolean = false, action: (Workbook) -> T): T {
        val original = Files.createTempFile("nsp-upload-", ".xlsx")
        try {
            Files.newOutputStream(original).use { it.write(bytes) }
            // WorkbookFactory já aceitava XLS nos leitores de Cirurgia/Parto; conserva essa compatibilidade.
            if (allowLegacy && (bytes.size < 2 || bytes[0] != 0x50.toByte() || bytes[1] != 0x4b.toByte()))
                return WorkbookFactory.create(original.toFile(), null, true).use(action)
            val compact = Files.createTempFile("nsp-compact-", ".xlsx")
            try {
                var hasFormula = false
                val path = try {
                    ZipSecureFile(original.toFile()).use { zip ->
                        ZipOutputStream(Files.newOutputStream(compact)).use { output ->
                            val entries = zip.entries
                            while (entries.hasMoreElements()) {
                                val entry = entries.nextElement()
                                output.putNextEntry(ZipEntry(entry.name))
                                zip.getInputStream(entry).use { input ->
                                    if ((entry.name.startsWith("xl/worksheets/") && entry.name.endsWith(".xml")) || entry.name == "xl/workbook.xml")
                                        hasFormula = compactSheet(input, output) || hasFormula
                                    else input.copyTo(output)
                                }
                                output.closeEntry()
                            }
                        }
                    }
                    compact
                } catch (_: StyleFormulaFound) { original }
                OPCPackage.open(path.toFile(), PackageAccess.READ).use { pkg ->
                    XSSFWorkbook(pkg).use { book ->
                        // Só o fim totalmente vazio: nunca interrompe em lacunas entre pacientes.
                        if (path == compact) book.forEach { sheet ->
                            while (sheet.lastRowNum > 1) {
                                val row = sheet.getRow(sheet.lastRowNum) ?: break
                                if (row.any { it.cellType != CellType.BLANK && (hasFormula || !(it.cellType == CellType.STRING && it.stringCellValue.isEmpty())) }) break
                                sheet.removeRow(row)
                            }
                        }
                        return action(book)
                    }
                }
            } finally { Files.deleteIfExists(compact) }
        } finally { Files.deleteIfExists(original) }
    }

    private class StyleFormulaFound : RuntimeException()

    private fun compactSheet(input: InputStream, output: OutputStream): Boolean {
        val factory = XMLInputFactory.newFactory().apply {
            setProperty(XMLInputFactory.SUPPORT_DTD, false)
            setProperty("javax.xml.stream.isSupportingExternalEntities", false)
        }
        val reader = factory.createXMLStreamReader(input)
        val writers = XMLOutputFactory.newFactory()
        val writer = writers.createXMLStreamWriter(output, "UTF-8")
        val buffer = StringWriter()
        val fragmentWriter = writers.createXMLStreamWriter(buffer)
        var cellWriter: XMLStreamWriter? = null
        var content = false
        var lastBlank: String? = null
        var hasFormula = false
        var formula: StringBuilder? = null
        try {
            while (reader.hasNext()) {
                val event = reader.next()
                if (event == START_ELEMENT && (reader.localName == "f" || reader.localName == "definedName")) {
                    formula = StringBuilder()
                    if (reader.localName == "f") { hasFormula = true; content = true }
                }
                if (event == CHARACTERS || event == CDATA) formula?.append(reader.text)
                if (event == END_ELEMENT && (reader.localName == "f" || reader.localName == "definedName")) {
                    if (STYLE_FORMULA.containsMatchIn(formula.toString())) throw StyleFormulaFound()
                    formula = null
                }
                if (event == START_ELEMENT && reader.localName == "c") {
                    buffer.buffer.setLength(0)
                    cellWriter = fragmentWriter
                    // String vazia é diferente de BLANK para COUNTA/ISBLANK.
                    content = reader.getAttributeValue(null, "t") in NON_BLANK_TYPES
                }
                if (event == START_ELEMENT && (reader.localName == "v" || reader.localName == "t")) content = true
                if (event == END_ELEMENT && reader.localName == "row") {
                    // Mantém a largura original mesmo quando a última célula está vazia.
                    lastBlank?.let { writer.writeCharacters(""); writer.flush(); output.write(it.toByteArray(Charsets.UTF_8)) }
                    lastBlank = null
                }
                copy(reader, cellWriter ?: writer, event)
                if (event == END_ELEMENT && reader.localName == "c") {
                    cellWriter!!.flush()
                    val xml = buffer.toString()
                    if (content) {
                        writer.writeCharacters(""); writer.flush(); output.write(xml.toByteArray(Charsets.UTF_8))
                        lastBlank = null
                    } else lastBlank = xml
                    cellWriter = null
                }
            }
            writer.flush()
            return hasFormula
        } finally {
            reader.close()
            // Não fecha output: pertence ao ZIP e será usado pela próxima entrada.
        }
    }

    private val NON_BLANK_TYPES = setOf("s", "str", "inlineStr", "b", "e")
    private val STYLE_FORMULA = Regex("(?i)(?:^|[^A-Z0-9_])(?:_xlfn[.])?CELL\\s*\\(")

    private fun copy(reader: XMLStreamReader, writer: XMLStreamWriter, event: Int) {
        when (event) {
            START_ELEMENT -> {
                writer.writeStartElement(reader.prefix.orEmpty(), reader.localName, reader.namespaceURI.orEmpty())
                for (i in 0 until reader.namespaceCount)
                    writer.writeNamespace(reader.getNamespacePrefix(i).orEmpty(), reader.getNamespaceURI(i).orEmpty())
                for (i in 0 until reader.attributeCount)
                    writer.writeAttribute(reader.getAttributePrefix(i).orEmpty(), reader.getAttributeNamespace(i).orEmpty(), reader.getAttributeLocalName(i), reader.getAttributeValue(i))
            }
            END_ELEMENT -> writer.writeEndElement()
            CHARACTERS, CDATA, SPACE -> writer.writeCharacters(reader.text)
            COMMENT -> writer.writeComment(reader.text)
            PROCESSING_INSTRUCTION -> writer.writeProcessingInstruction(reader.piTarget, reader.piData)
            DTD, ENTITY_REFERENCE -> error("XML não permitido na planilha")
        }
    }
}
