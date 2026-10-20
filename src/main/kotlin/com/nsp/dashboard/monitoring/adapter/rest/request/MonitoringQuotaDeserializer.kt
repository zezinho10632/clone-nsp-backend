package com.nsp.dashboard.monitoring.adapter.rest.request

import tools.jackson.core.JsonParser
import tools.jackson.core.JsonToken
import tools.jackson.databind.DeserializationContext
import tools.jackson.databind.ValueDeserializer

/** A quantidade não pode ser truncada nem convertida de texto. */
class MonitoringQuotaDeserializer : ValueDeserializer<Int>() {
    override fun deserialize(parser: JsonParser, context: DeserializationContext): Int {
        if (parser.currentToken() != JsonToken.VALUE_NUMBER_INT) return context.reportInputMismatch(Int::class.java, "Quantidade deve ser inteira")
        return parser.intValue
    }
}
