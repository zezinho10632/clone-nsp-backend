package com.nsp.dashboard.monitoring.domain

object MonitoringMetas {
    val patient = listOf("01", "02", "03", "06", "07")
    val all = listOf("01", "02", "03", "05", "06", "07")
    /** Meta 7.1 (só no perfil neonatal): só para noção; fica fora do Dashboard, da aprovação, do Boletim, do progresso e da escolha. */
    const val careMeta = "71"
    fun display(meta: String) = if (meta == careMeta) "7.1" else meta
    /** Todas as metas do Painel permitem marcar o que vai ao Dashboard. */
    val choosable = all
    /** Linha de admissão (nível de risco) das metas 06 e 07: não entra no %, mas pode ser a escolhida (vale o % de avaliados na admissão). */
    val admissionQuestion = mapOf("06" to "escala_adm", "07" to "risco_adm")
    /** Meta 05 só tem uma opção: o % geral de adesão (não há escolha por categoria nem por momento). */
    const val hygieneChoice = "adesao"
    /** Pergunta fixa que a 06 e a 07 levam ao Dashboard quando a unidade não escolhe. */
    const val dailyQuestion = "diaria"
    val defaultQuotas = all.associateWith { if (it == "05") 20 else 15 }
    val moments = listOf("antes_contato", "antes_asseptico", "apos_fluidos", "apos_contato", "apos_areas")
    val momentLabels = mapOf("antes_contato" to "Antes do contato com o paciente", "antes_asseptico" to "Antes de procedimento asséptico", "apos_fluidos" to "Após risco de exposição a fluidos corporais", "apos_contato" to "Após o contato com o paciente", "apos_areas" to "Após contato com áreas próximas ao paciente")
    val actions = listOf("HIGIENIZOU COM ÁGUA E SABÃO", "HIGIENIZOU COM ÁLCOOL GEL", "NÃO HIGIENIZOU")
    val shifts = listOf("MATUTINO", "VESPERTINO", "NOTURNO")
    val techniques = listOf("TÉCNICA CORRETA", "TÉCNICA INCORRETA", "NÃO SE APLICA")
    val professionals = listOf("ENFERMEIRA(O)", "MÉDICO(A)", "FISIOTERAPEUTA", "TEC. EM ENFERMAGEM", "RESIDENTE MEDICINA", "INTERNO MÉDICO", "RESIDENTE ENFERMAGEM", "RESIDENTE NUTRIÇÃO", "ASSISTENTE SOCIAL", "AGENTE DE TRANSPORTE", "TÉC. BASAN", "TÉC. RADIOLOGIA", "PSICÓLOGA(O)", "ESTÁGIO ENFERMAGEM", "ESTÁGIO PSICOLOGIA", "ESTÁGIO FISIOTERAPIA", "COPEIRA", "TEC. LABORATÓRIO", "FONOAUDIÓLOGA(O)", "OUTROS")
    val locked = mapOf("03" to setOf("infusao"), "06" to setOf("escala_adm", "diaria"), "07" to setOf("risco_adm", "diaria"))
}
