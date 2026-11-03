package com.nsp.dashboard.shared.domain

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class PatientInitialsTest {
    @Test fun `LGPD converte nomes ficticios e preserva iniciais sem alterar novamente`() {
        mapOf("JOAO DA SILVA SANTOS" to "JSS", "Ana e Maria Souza" to "AMS",
            "  Ágata, de Çedro-dos Élios  " to "ACE", "dália Da duna DO dado DAS dunas DOS dardos E delta" to "DDDDDD",
            "mr" to "M", "MR" to "MR", "M.R." to "MR", "D.E." to "DE", "Dora Ester" to "DE",
            "de" to "", "" to "", "  ...  " to "", "  álvaro  " to "A").forEach { (input, expected) ->
            assertEquals(expected, PatientInitials.of(input), input)
            assertEquals(expected, PatientInitials.of(PatientInitials.of(input)), "Idempotência: $input")
        }
    }
}
