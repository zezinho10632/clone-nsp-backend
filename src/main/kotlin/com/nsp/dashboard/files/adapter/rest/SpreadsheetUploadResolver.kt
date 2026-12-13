package com.nsp.dashboard.files.adapter.rest

import com.nsp.dashboard.files.adapter.rest.request.*
import com.nsp.dashboard.files.domain.*
import com.nsp.dashboard.files.usecase.port.SpreadsheetReaderPort
import org.springframework.core.MethodParameter
import org.springframework.stereotype.Component
import org.springframework.web.bind.support.WebDataBinderFactory
import org.springframework.web.context.request.NativeWebRequest
import org.springframework.web.method.support.HandlerMethodArgumentResolver
import org.springframework.web.method.support.ModelAndViewContainer
import org.springframework.web.multipart.MultipartHttpServletRequest

@Component
class SpreadsheetUploadResolver(private val reader: SpreadsheetReaderPort) : HandlerMethodArgumentResolver {
    override fun supportsParameter(parameter: MethodParameter) = parameter.hasParameterAnnotation(SpreadsheetUpload::class.java)
    override fun resolveArgument(parameter: MethodParameter, container: ModelAndViewContainer?, request: NativeWebRequest, binder: WebDataBinderFactory?): Any {
        val multipart = request.getNativeRequest(MultipartHttpServletRequest::class.java) ?: throw SpreadsheetBadRequest()
        val file = multipart.getFile("file") ?: throw SpreadsheetBadRequest()
        val month = request.getParameter("month")?.toIntOrNull() ?: throw SpreadsheetBadRequest()
        val year = request.getParameter("year")?.toIntOrNull() ?: throw SpreadsheetBadRequest()
        if (month !in 1..12) throw SpreadsheetValidationException("month", "deve estar entre 1 e 12")
        if (year !in 2000..2100) throw SpreadsheetValidationException("year", "deve estar entre 2000 e 2100")
        val blocks = blocks(request.getParameterValues("blocks"))
        if (file.isEmpty) throw SpreadsheetBadRequest()
        // não observado: extensão OOXML obrigatória e limite de upload explicitado no contrato novo.
        if (file.originalFilename?.endsWith(".xlsx", ignoreCase = true) != true)
            throw SpreadsheetValidationException("file", "deve ser um arquivo .xlsx")
        val parsed = SpreadsheetPolicy.parse(reader.read(file.bytes))
        // A regra é do domínio; chamada aqui só para que escolha ou aba inválida responda 400 antes da checagem de permissão (como antes).
        parsed.selection(blocks)
        return SpreadsheetImportRequest(month, year, parsed, file.originalFilename.orEmpty(), blocks)
    }

    /** "NOTIFICATIONS, adverse_events" → blocos; sem caixa e sem espaços. Ausente ou vazio → nulo (todos os que têm dado). */
    private fun blocks(values: Array<String>?): Set<SpreadsheetBlock>? {
        val names = values.orEmpty().flatMap { it.split(',') }.map { name -> name.filterNot(Char::isWhitespace) }.filter { it.isNotEmpty() }
        if (names.isEmpty()) return null
        return names.map { name -> SpreadsheetBlock.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: throw SpreadsheetValidationException("blocks", "${SpreadsheetMessages.UNKNOWN_BLOCK} ${name.take(40)}. " +
                "Use ${SpreadsheetBlock.entries.joinToString(", ")}.") }.toSet()
    }
}
