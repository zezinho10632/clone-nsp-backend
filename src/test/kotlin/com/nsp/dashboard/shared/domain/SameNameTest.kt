package com.nsp.dashboard.shared.domain

import org.junit.jupiter.api.Test
import kotlin.test.*

class SameNameTest {
    @Test fun `mesma descricao com acento maiuscula e plural`() {
        assertEquals(SameName.key("FALHA NA ASSISTÊNCIA DE ENFERMAGEM"), SameName.key("falha na assistencia de enfermagem"))
        assertEquals(SameName.key("FALHA NA IDENTIFICAÇÃO DO PACIENTE"), SameName.key("FALHAS NA IDENTIFICAÇÃO DO PACIENTE"))
        assertEquals(SameName.key("FALHA NO EXAME DE IMAGEM"), SameName.key("FALHAS NOS EXAMES DE IMAGEM"))
        assertEquals(SameName.key("FALHA NA IDENTIFICAÇÃO"), SameName.key("FALHAS NAS IDENTIFICAÇÕES"))
    }
    @Test fun `erros de digitacao e PAV-PAVM do relatorio do NQSP somam`() {
        assertEquals(SameName.key("FALHA NA INFRAESTRUTURA"), SameName.key("FALHA NA INFRASESTRUTURA"))
        assertEquals(SameName.key("OUTRO PROFISSIONAL ASSISTENCIAL"), SameName.key("OUTRO PROFFISIONAL ASSISTENCIAL"))
        assertEquals(SameName.key("PAV"), SameName.key("PAVM"))
        assertEquals(SameName.key("OUTRA CATEGORIA PROFISSIONAL"), SameName.key("OUTRAS CATEGORIAS PROFISSIONAIS"))
    }
    @Test fun `nomes diferentes continuam diferentes`() {
        assertNotEquals(SameName.key("FALHA NA ASSISTÊNCIA MULTIDISCIPLINAR"), SameName.key("OUTRAS FALHAS NA ASSISTÊNCIA MULTIDISCIPLINAR"))
        assertNotEquals(SameName.key("LP GRAU II"), SameName.key("LP GRAU III"))
    }
}
