package com.nsp.dashboard.birth.domain

data class BirthQuestion(val key: String, val column: String, val label: String, val kind: String, val moment: String,
    val type: String = "yn", val options: List<String>? = null, val detail: String? = null, val detailLabel: String? = null)
data class BirthMoment(val id: String, val acronym: String, val title: String, val short: String, val questions: List<BirthQuestion>)
object BirthCatalog {
    const val meta = 80
    val risks = listOf("BAIXO RISCO", "MÉDIO RISCO", "ALTO RISCO")
    val categories = listOf("ENFERMEIRA", "TÉCNICA DE ENFERMAGEM", "ANESTESIOLOGISTA", "OBSTETRA", "NEONATOLOGISTA")
    val signatures = listOf("CONDUTOR", "ENFERMEIRA", "ANESTESIOLOGISTA", "CIRURGIÃO")
    val signatureLabels = linkedMapOf("CONDUTOR" to "Condutor (técnico de enfermagem)", "ENFERMEIRA" to "Enfermeira", "ANESTESIOLOGISTA" to "Anestesiologista", "CIRURGIÃO" to "Cirurgião")
    val moments = listOf(
        BirthMoment("signin","Sign in","Antes da anestesia","Antes da anestesia", listOf(
            BirthQuestion("pulseira","E","Paciente com pulseira de identificação","conf","signin","yn",null,null,null),
            BirthQuestion("nome_ig","K","Confirmado nome e idade gestacional da paciente","conf","signin","yn",null,null,null),
            BirthQuestion("procedimento","L","Procedimento confirmado com a paciente","conf","signin","yn",null,null,null),
            BirthQuestion("termos","V","Termos assinados (laqueadura, anestésico e consentimento livre e esclarecido)","conf","signin","yn",null,null,null),
            BirthQuestion("alergia","F","Alergia conhecida","info","signin","yn",null,"text","Qual?"),
            BirthQuestion("adornos","G","Retirado próteses e adornos","conf","signin","yn",null,null,null),
            BirthQuestion("jejum","H","Jejum adequado","conf","signin","yn",null,"text","Tempo de jejum"),
            BirthQuestion("sorologia","I","Alterações nos exames sorológicos","info","signin","yn",null,"text","Qual?"),
            BirthQuestion("risco_hpp","J","Estratificação de risco para perda sanguínea / HPP","info","signin","risk",listOf("BAIXO RISCO","MÉDIO RISCO","ALTO RISCO"),null,null),
            BirthQuestion("equipe_sala","M","Equipe em sala","conf","signin","yn",null,null,null),
            BirthQuestion("categorias","N","Categorias profissionais presentes em sala","info","signin","multi",listOf("ENFERMEIRA","TÉCNICA DE ENFERMAGEM","ANESTESIOLOGISTA","OBSTETRA","NEONATOLOGISTA"),null,null),
            BirthQuestion("materiais","O","Confirmação dos materiais, instrumentos e integrador preenchido","conf","signin","yn",null,null,null),
            BirthQuestion("vad_equip","P","Equipamento para via aérea difícil disponível","conf","signin","yn",null,null,null),
            BirthQuestion("uti_materna","Q","Necessitará de UTI materna","info","signin","yn",null,null,null),
            BirthQuestion("uti_neonatal","R","Necessitará de UTI neonatal","info","signin","yn",null,null,null),
            BirthQuestion("reserva_sangue","S","Reserva de sangue","info","signin","yn",null,null,null),
            BirthQuestion("reanimacao_neo","T","Material de reanimação neonatal disponível","conf","signin","yn",null,null,null),
            BirthQuestion("berco","U","Berço montado, aquecido e conferido","conf","signin","yn",null,null,null)
        )),
        BirthMoment("timeout","Time out","Antes da incisão","Antes da incisão", listOf(
            BirthQuestion("equipe_apresentou","W","A equipe se apresentou à paciente","conf","timeout","yn",null,null,null),
            BirthQuestion("profilaxia_atb","X","Realizada profilaxia antimicrobiana","conf","timeout","yn",null,null,null),
            BirthQuestion("inst_inicial","Y","Contagem de instrumentos inicial","conf","timeout","yn",null,"qty","Quantidade"),
            BirthQuestion("comp_inicial","Z","Contagem de compressas inicial","conf","timeout","yn",null,"qty","Quantidade")
        )),
        BirthMoment("signout","Sign out","Antes da saída da sala","Antes da saída", listOf(
            BirthQuestion("inst_final","AA","Contagem de instrumentos final","conf","signout","yn",null,"qty","Quantidade"),
            BirthQuestion("comp_final","AB","Contagem de compressas final","conf","signout","yn",null,"qty","Quantidade"),
            BirthQuestion("pulseira_rn","AC","Pulseira de identificação do RN e da genitora colocada e conferida com a genitora","conf","signout","yn",null,null,null),
            BirthQuestion("ocitocina","AD","Ocitocina profilática","conf","signout","yn",null,null,null),
            BirthQuestion("problema_materiais","AE","Houve problema com materiais, equipamentos ou instrumental","info","signout","yn",null,"text","Qual?"),
            BirthQuestion("intercorrencia","AF","Houve intercorrência com a paciente","info","signout","yn",null,"text","Qual?")
        )),
        BirthMoment("pos","Pós-parto","Recuperação pós-parto","Recuperação", listOf(
            BirthQuestion("pinard_loquiacao","AG","Checado formação do globo de Pinard, loquiação e penso cirúrgico","conf","pos","yn",null,null,null),
            BirthQuestion("pinard_presente","AK","Globo de segurança de Pinard presente","conf","pos","yn",null,null,null),
            BirthQuestion("rn_genitora_pulseira","AH","RN e genitora com pulseira de identificação","conf","pos","yn",null,null,null),
            BirthQuestion("meows","AL","Checado MEOWS obstétrico","conf","pos","yn",null,null,null),
            BirthQuestion("dnv","AM","DNV preenchida","conf","pos","yn",null,null,null)
        )),
        BirthMoment("assinaturas","Assinaturas","Assinaturas do checklist","Assinaturas", listOf(
            BirthQuestion("assinaturas","AN","Assinaturas","info","assinaturas","multi",listOf("CONDUTOR","ENFERMEIRA","ANESTESIOLOGISTA","CIRURGIÃO"),null,null)
        ))
    )
    val questions = moments.flatMap { it.questions }
}
