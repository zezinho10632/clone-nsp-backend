package com.nsp.dashboard.monitoring.domain

object MonitoringMetas {
    val patient = listOf("01", "02", "03", "06", "07")
    val all = listOf("01", "02", "03", "05", "06", "07")
    val defaultQuotas = all.associateWith { if (it == "05") 20 else 15 }
    val moments = listOf("antes_contato", "antes_asseptico", "apos_fluidos", "apos_contato", "apos_areas")
    val momentLabels = mapOf("antes_contato" to "Antes do contato com o paciente", "antes_asseptico" to "Antes de procedimento asséptico", "apos_fluidos" to "Após risco de exposição a fluidos corporais", "apos_contato" to "Após o contato com o paciente", "apos_areas" to "Após contato com áreas próximas ao paciente")
    val actions = listOf("HIGIENIZOU COM ÁGUA E SABÃO", "HIGIENIZOU COM ÁLCOOL GEL", "NÃO HIGIENIZOU")
    val shifts = listOf("MATUTINO", "VESPERTINO", "NOTURNO")
    val techniques = listOf("TÉCNICA CORRETA", "TÉCNICA INCORRETA", "NÃO SE APLICA")
    val professionals = listOf("ENFERMEIRA(O)", "MÉDICO(A)", "FISIOTERAPEUTA", "TEC. EM ENFERMAGEM", "RESIDENTE MEDICINA", "INTERNO MÉDICO", "RESIDENTE ENFERMAGEM", "RESIDENTE NUTRIÇÃO", "ASSISTENTE SOCIAL", "AGENTE DE TRANSPORTE", "TÉC. BASAN", "TÉC. RADIOLOGIA", "PSICÓLOGA(O)", "ESTÁGIO ENFERMAGEM", "ESTÁGIO PSICOLOGIA", "ESTÁGIO FISIOTERAPIA", "COPEIRA", "TEC. LABORATÓRIO", "FONOAUDIÓLOGA(O)", "OUTROS")
    val locked = mapOf("03" to setOf("infusao"), "06" to setOf("escala_adm", "diaria"), "07" to setOf("risco_adm", "diaria"))
}
