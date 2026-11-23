# Monitoramento das metas: cálculos
Tela: /monitoring/panel

## Como é calculado o percentual de cada pergunta do monitoramento
No monitoramento das metas 01, 02, 03, 06 e 07, cada pergunta que "Entra no percentual" é calculada assim:

**% da pergunta = SIM ÷ (SIM + NÃO) × 100**

- **NÃO SE APLICA fica fora da conta.** "Válidos" = SIM + NÃO.
- Pacientes marcados "Não se aplica a este paciente" naquela meta não entram.
- Perguntas que não apareceram para o paciente (por exemplo, a "Conferência do rótulo" quando não há infusão) não entram.
- Pacientes excluídos não entram.

Exemplo: 10 SIM e 5 NÃO são 15 válidos, 66,7%. Com 14 SIM e 1 NÃO SE APLICA, dá 100%. O resultado é arredondado com 1 casa decimal; sem nenhum válido, aparece "—". No Painel do monitoramento, aba Por meta, cada pergunta mostra Sim, Não, N/A, Válidos e %.

## Como é calculado o percentual da meta no monitoramento
O percentual de uma meta (01, 02, 03, 06 ou 07) é a **média dos percentuais das perguntas** que entram no percentual e que tiveram pelo menos 1 resposta válida (SIM ou NÃO) no mês. Perguntas marcadas "Só informação" não entram. O Painel do monitoramento lembra: "Percentual da meta = média das perguntas."

A **Meta 05 (higiene das mãos)** é calculada por momento observado:

**adesão = momentos em que higienizou ÷ momentos observados × 100**

"Higienizou" é Água e sabão ou Álcool gel. Cada momento preenchido é uma oportunidade. O painel também mostra a adesão por categoria profissional e por momento, a **Técnica correta** (TÉCNICA CORRETA ÷ técnicas Correta ou Incorreta, sem as NÃO SE APLICA) e quantas observações estavam **Com adorno**.

## Como são calculados os níveis de risco de queda e de LP no monitoramento
Os níveis de risco vêm de duas perguntas: na Meta 06, "Escala de risco de queda na admissão" (BAIXO, MÉDIO, ALTO, NÃO AVALIADO); na Meta 07, "Risco na admissão" (SEM RISCO, BAIXO, MODERADO, ALTO, MUITO ALTO, NÃO AVALIADO).

- **Avaliados na admissão** = respostas diferentes de NÃO AVALIADO ÷ total de respostas × 100.
- O % de **cada nível** é calculado **sobre os avaliados** (sem os NÃO AVALIADO).

No Painel, aba Por meta, aparece "Avaliação na admissão · meta de qualidade 95%", com "aplicada em X de Y". Pacientes com "não se aplica" naquela meta não entram.

## O que entra nos indicadores quando a unidade é aprovada
Desde 27/10/2026 o envio do colaborador vai para **Aprovar monitoramento**. Quando o administrador aprova a unidade, o resultado do mês vai para os indicadores do setor, os mesmos da tela Indicadores:
- Pulseira completa = % da Meta 01; Comunicação com o paciente = % da Meta 02; Medicação identificada = % da Meta 03; Adesão à higiene das mãos = adesão da Meta 05.
- Risco de queda na admissão = avaliados da Meta 06; Risco de queda diária = % da pergunta "Escala de risco de queda diária".
- Risco de LP na admissão = avaliados da Meta 07; Risco de LP diária = % da pergunta "Escala de LPP diária".
- Risco de Queda: Alto, Médio e Baixo. Risco de LP: Muito alto, Alto, Moderado, Baixo e Sem risco; o campo Médio da LP fica vazio. "Não avaliado" é só uma opção da pesquisa: entra em "avaliados na admissão" e não aparece no painel.

No Painel, o quadro "O que entra na Conformidade e na Série Histórica" mostra esses 8 valores.

## Como é contado o progresso X de Y no monitoramento
O progresso compara os lançamentos **completos** com a quantidade exigida na Distribuição:
- Metas 01, 02, 03, 06 e 07: desde 03/11/2026, todo paciente salvo conta em cada meta que se aplica a ele, mesmo com perguntas em branco. Só não conta na meta marcada "não se aplica".
- Meta 05: a observação salva conta; nas unidades do tipo UTI, só a observação com categoria, turno, adorno, técnica e pelo menos um momento. O tipo da unidade (UTI ou Enfermaria) é escolhido na tela Regras por unidade (menu Monitoramento → Regras por unidade).

Exemplo: "Meta 01: 12 de 15". O **total da unidade** soma, para cada meta, o menor valor entre lançados e exigidos; ou seja, lançar mais que o exigido numa meta não compensa outra. As quantidades padrão são 15 por meta e 20 na Meta 05.

## O que significam as cores dos percentuais no monitoramento
No Painel do monitoramento e no Raio-X, as cores comparam o percentual com a meta de qualidade:
- **na meta** (verde): igual ou acima da meta;
- **perto**: até 10 pontos abaixo da meta;
- **longe**: mais de 10 pontos abaixo da meta;
- sem dado: "—".

A meta de qualidade é **80%** na maioria dos indicadores e **95%** na avaliação de risco na admissão (queda e LP).
