package com.nsp.dashboard.xray.usecase.port

import com.nsp.dashboard.xray.domain.XrayReading

sealed interface XrayNarration {
    data class Written(val json: String, val model: String) : XrayNarration
    data object Disabled : XrayNarration
    data object RateLimited : XrayNarration
    data object Failed : XrayNarration
}
fun interface XrayNarratorPort { fun narrate(prompt: String): XrayNarration }
interface XrayReadingCodecPort {
    fun parse(json: String): XrayReading?
    fun stringify(value: Any?): String
}
