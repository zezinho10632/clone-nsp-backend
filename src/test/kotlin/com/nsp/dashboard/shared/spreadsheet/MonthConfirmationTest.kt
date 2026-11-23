package com.nsp.dashboard.shared.spreadsheet

import org.junit.jupiter.api.Test
import kotlin.test.*

class MonthConfirmationTest {
    @Test fun `mes por extenso`() {
        assertEquals("outubro de 2026", MonthConfirmation.text("2026-10"))
        assertEquals("março de 2027", MonthConfirmation.text("2027-03"))
        assertEquals("2026-13", MonthConfirmation.text("2026-13"))
    }
    @Test fun `aceita o mes por extenso sem diferenciar maiusculas, acentos e espacos, e o formato antigo`() {
        listOf("outubro de 2026","Outubro de 2026","  OUTUBRO   DE  2026 ","2026-10").forEach { assertTrue(MonthConfirmation.matches(it,"2026-10"),it) }
        listOf("marco de 2027","Março de 2027","MARÇO DE 2027").forEach { assertTrue(MonthConfirmation.matches(it,"2027-03"),it) }
    }
    @Test fun `recusa outro mes, texto incompleto e vazio`() {
        listOf("novembro de 2026","outubro","outubro 2026","10/2026","2026-11",""," ",null).forEach { assertFalse(MonthConfirmation.matches(it,"2026-10"),"$it") }
    }
}
