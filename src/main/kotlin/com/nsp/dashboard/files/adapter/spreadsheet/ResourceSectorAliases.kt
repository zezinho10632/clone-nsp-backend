package com.nsp.dashboard.files.adapter.spreadsheet

import com.nsp.dashboard.files.usecase.port.SectorAliasesPort
import org.springframework.core.io.ClassPathResource
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

@Component
class ResourceSectorAliases(mapper: ObjectMapper) : SectorAliasesPort {
    private val values = ClassPathResource("files/sector-aliases.json").inputStream.use { stream ->
        mapper.readTree(stream).properties().associate { it.key to it.value.asString() }
    }
    override fun aliases() = values
}
