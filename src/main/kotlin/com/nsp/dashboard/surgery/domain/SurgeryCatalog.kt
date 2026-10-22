package com.nsp.dashboard.surgery.domain

data class SurgeryCondition(val key: String, val value: String)
data class SurgeryQuestion(val key: String, val column: String, val label: String, val kind: String, val moment: String, val whenCondition: SurgeryCondition? = null) {
    fun applies(answers: Map<String, String>) = whenCondition?.let { answers[it.key] == it.value } ?: true
}
data class SurgeryMoment(val id: String, val acronym: String, val title: String, val short: String, val questions: List<SurgeryQuestion>)
object SurgeryCatalog {
    const val meta = 80
    val sectors = linkedMapOf("HH" to "Hospital do Homem", "CC" to "Centro Cirúrgico")
    val units = listOf("UTI GERAL 1", "UTI GERAL 2", "CARDIOVASCULAR", "UTI CIRÚRGICA", "UTI NEUROLÓGICA", "UTI PEDIÁTRICA", "UCINCO", "CHD", "UTI NEONATAL", "4B", "4C", "CO", "INTER B", "INTER C", "1A", "1B", "1C", "2A", "2C", "EME. ADULTO", "EME. PED", "UAVC", "ONCOHEMATO")
    val answers = listOf("SIM", "NÃO", "NÃO SE APLICA")
    val moments = listOf(
        SurgeryMoment("signin", "Sign in", "Antes da indução anestésica", "Antes da indução", listOf(
            SurgeryQuestion("nome", "H", "Nome do paciente confirmado", "conf", "signin", null),
            SurgeryQuestion("ignorado", "I", "Paciente ignorado (sem identificação)", "info", "signin", null),
            SurgeryQuestion("termo_cir", "J", "Termo de consentimento da cirurgia", "conf", "signin", null),
            SurgeryQuestion("termo_anest", "K", "Termo de consentimento da anestesia", "conf", "signin", null),
            SurgeryQuestion("sitio", "L", "Sítio cirúrgico confirmado", "conf", "signin", null),
            SurgeryQuestion("procedimento", "M", "Procedimento confirmado", "conf", "signin", null),
            SurgeryQuestion("lateralidade", "N", "Demarcação da lateralidade", "conf", "signin", null),
            SurgeryQuestion("alergia", "O", "Alergia ou reação conhecida", "info", "signin", null),
            SurgeryQuestion("acesso", "P", "Acesso venoso pérvio", "conf", "signin", null),
            SurgeryQuestion("materiais", "Q", "Materiais e equipamentos disponíveis, testados e funcionando", "conf", "signin", null),
            SurgeryQuestion("opme", "R", "OPME disponível em sala operatória", "conf", "signin", null),
            SurgeryQuestion("atb_necessidade", "S", "Necessidade de antibiótico profilático", "info", "signin", null),
            SurgeryQuestion("equip_anest", "T", "Funcionamento adequado do equipamento anestésico", "conf", "signin", null),
            SurgeryQuestion("monitorizacao", "U", "Monitorização do paciente", "conf", "signin", null),
            SurgeryQuestion("medicacoes", "V", "Medicações anestésicas em sala", "conf", "signin", null),
            SurgeryQuestion("vad", "W", "Paciente possui via aérea difícil", "info", "signin", null),
            SurgeryQuestion("vad_equip", "X", "Equipamento para via aérea difícil disponível", "conf", "signin", SurgeryCondition("vad", "SIM")),
            SurgeryQuestion("perda_sangue", "Y", "Risco de perda sanguínea (> 500 ml no adulto ou > 7 ml/kg na criança até 8 anos)", "info", "signin", null),
            SurgeryQuestion("reserva_sangue", "Z", "Reserva de sangue", "conf", "signin", SurgeryCondition("perda_sangue", "SIM")),
            SurgeryQuestion("reserva_uti", "AA", "Reserva de UTI", "info", "signin", null),
            SurgeryQuestion("leito", "AB", "Leito confirmado", "conf", "signin", SurgeryCondition("reserva_uti", "SIM")),
            SurgeryQuestion("tev", "AC", "Profilaxia de TEV intraoperatória", "info", "signin", null),
            SurgeryQuestion("hipotermia", "AD", "Risco de hipotermia", "info", "signin", null),
            SurgeryQuestion("aquecedor", "AE", "Aquecedor disponível", "conf", "signin", SurgeryCondition("hipotermia", "SIM"))
        )),
        SurgeryMoment("timeout", "Time out", "Antes da incisão cirúrgica", "Antes da incisão", listOf(
            SurgeryQuestion("equipe", "AG", "Nome e função da equipe cirúrgica apresentados", "conf", "timeout", null),
            SurgeryQuestion("to_sitio", "AH", "Sítio cirúrgico confirmado", "conf", "timeout", null),
            SurgeryQuestion("to_procedimento", "AI", "Procedimento confirmado", "conf", "timeout", null),
            SurgeryQuestion("atb_60", "AJ", "Antibiótico profilático até 60 min antes da incisão", "conf", "timeout", SurgeryCondition("atb_necessidade", "SIM")),
            SurgeryQuestion("esterilizacao", "AK", "Esterilização dos instrumentais adequada (embalagem íntegra, validade, integrador químico)", "conf", "timeout", null),
            SurgeryQuestion("cont_compressas", "AL", "Contagem de compressas", "conf", "timeout", null),
            SurgeryQuestion("cont_instrumentais", "AM", "Contagem de instrumentais", "conf", "timeout", null),
            SurgeryQuestion("cont_perfuro", "AN", "Contagem de perfurocortantes", "conf", "timeout", null)
        )),
        SurgeryMoment("signout", "Sign out", "Antes da saída do paciente da sala", "Antes da saída", listOf(
            SurgeryQuestion("proc_realizado", "AP", "Procedimento cirúrgico realizado registrado", "conf", "signout", null),
            SurgeryQuestion("so_compressas", "AQ", "Contagem de compressas correta", "conf", "signout", null),
            SurgeryQuestion("so_instrumentais", "AR", "Contagem de instrumentais correta", "conf", "signout", null),
            SurgeryQuestion("so_perfuro", "AS", "Contagem de perfurocortantes correta", "conf", "signout", null),
            SurgeryQuestion("biopsia", "AT", "Houve amostra para biópsia", "info", "signout", null),
            SurgeryQuestion("biopsia_id", "AU", "Amostra devidamente identificada", "conf", "signout", SurgeryCondition("biopsia", "SIM")),
            SurgeryQuestion("problema_equip", "AV", "Houve problema com equipamento a resolver", "info", "signout", null),
            SurgeryQuestion("intercorrencia", "AW", "Houve intercorrência com o paciente", "info", "signout", null),
            SurgeryQuestion("cuidados_cir", "AX", "Cuidados importantes para a recuperação cirúrgica", "conf", "signout", null),
            SurgeryQuestion("cuidados_anest", "AY", "Cuidados importantes para a recuperação anestésica", "conf", "signout", null)
        )),
        SurgeryMoment("assinaturas", "Assinaturas", "Assinaturas da lista", "Assinaturas", listOf(
            SurgeryQuestion("ass_condutor", "AZ", "Assinatura do condutor da lista", "conf", "assinaturas", null),
            SurgeryQuestion("ass_anestesista", "BA", "Assinatura do anestesista", "conf", "assinaturas", null),
            SurgeryQuestion("ass_cirurgiao", "BB", "Assinatura do cirurgião", "conf", "assinaturas", null),
            SurgeryQuestion("ass_enfermeira", "BC", "Assinatura da enfermeira", "conf", "assinaturas", null)
        ))
    )
    val questions = moments.flatMap { it.questions }
}
