# Cirurgia Segura
Tela: /cirurgia-segura

## Para que serve o sistema Cirurgia Segura
O sistema **Cirurgia Segura** registra o checklist de cirurgia segura da OMS por momentos e mostra os resultados. Ele tem três telas no menu:
- **Central**: indicadores de conformidade dos checklists (não abre para o colaborador);
- **Novo checklist**: preencher um checklist;
- **Lançamentos**: a lista de checklists (para o colaborador, aparece como **Meus lançamentos**).

Os dados vêm da planilha 2026 (importada) e dos checklists lançados no sistema. A meta de conformidade é **80%**.

## Quais são os momentos do checklist de Cirurgia Segura
Tela: /cirurgia-checklist
O checklist (menu Cirurgia Segura → Novo checklist) tem uma etapa de dados e quatro momentos:
1. **Procedimento** (Dados do procedimento): setor, unidade e datas.
2. **Sign in**: antes da indução anestésica.
3. **Time out**: antes da incisão cirúrgica.
4. **Sign out**: antes da saída do paciente da sala.
5. **Assinaturas**: assinaturas da lista (condutor, anestesista, cirurgião e enfermeira).

Cada pergunta é respondida com **SIM**, **NÃO** ou **NÃO SE APLICA**. Algumas perguntas só aparecem quando a anterior foi SIM (por exemplo, "Equipamento para via aérea difícil disponível" aparece quando "Paciente possui via aérea difícil" é SIM). Os momentos podem ser preenchidos na hora em que acontecem: salve o Sign in antes da indução, o Time out antes da incisão e o Sign out antes da saída da sala.

## Como preencher um checklist de Cirurgia Segura
Tela: /cirurgia-checklist
No menu Cirurgia Segura → Novo checklist:
1. Na etapa **Dados do procedimento**, escolha o **Setor onde a cirurgia acontece \*** (Hospital do Homem ou Centro Cirúrgico), a **Unidade de origem do paciente \*** e a **Data do procedimento \***. Opcionais: Data de admissão, Data da coleta, Iniciais do paciente (ex.: J.C.S) e Registro.
2. Clique em **Salvar e ir para Sign in** e responda as perguntas. Repita para Time out, Sign out e Assinaturas.
3. No último momento, clique em **Concluir checklist**.

Você pode clicar em **Salvar** a qualquer momento e voltar depois. Sem setor, unidade e data do procedimento aparece "Preencha setor, unidade e data do procedimento". Ao concluir com momentos incompletos: "Salvo. Ainda falta completar: …". Completo: "Checklist concluído".

## Como é calculada a conformidade do checklist de Cirurgia Segura
No checklist de Cirurgia Segura, o quadro **Conformidade até agora** mostra:

**conformidade = respostas SIM ÷ (respostas SIM + NÃO) × 100**

Só entram as perguntas marcadas "Conta na conformidade" e que se aplicam (as condicionais só contam quando aparecem). NÃO SE APLICA e perguntas em branco não entram. Perguntas marcadas "Perfil do procedimento (não conta na conformidade)" só descrevem o caso.

As cores comparam com a meta de 80%. Na Central, o mesmo cálculo é feito somando as respostas de todos os checklists do período.

## Quem pode alterar um checklist de Cirurgia Segura
Na Cirurgia Segura, o **colaborador** só altera os checklists que ele mesmo lançou. Ao abrir o checklist de outra pessoa, aparece "Só quem lançou ou o gestor altera este checklist. Você está vendo em modo leitura." Gestor e administrador podem alterar qualquer checklist.

No topo do checklist aparece "Lançado por" (e "alterado por", quando houver) ou, para os que vieram da planilha, "Importado da planilha 2026 · aba …, linha … · competência …". Se a data foi digitada errada na planilha, aparece "Data digitada errada na planilha".

Se sair com alterações não salvas, abre "Sair sem salvar?"; escolha **Sair sem salvar** ou feche a janela para continuar.

## Como usar a lista de Lançamentos da Cirurgia Segura
Tela: /cirurgia-lancamentos
Em Cirurgia Segura → Lançamentos (ou Meus lançamentos, para o colaborador), cada checklist mostra competência, data do procedimento, paciente (iniciais), setor, unidade, quem lançou, o estado de cada momento (completo, parcial ou pendente), a conformidade e quantas falhas (respostas NÃO) teve.

Filtros: **Competência**, **Setor**, **Situação** (Todas, Completos, Em andamento, Com algum NÃO, Data digitada errada) e **Buscar** (unidade, iniciais, registro ou quem lançou). Clique no checklist para abrir. O colaborador vê só os checklists que lançou. O botão **Novo checklist** abre um checklist em branco.

## O que mostra a Central da Cirurgia Segura
Na **Central da Cirurgia Segura** (menu Cirurgia Segura → Central), escolha o período em **De** e **Até**, o **Setor** e a **Unidade de origem**. O topo mostra:
- **Checklists lançados** (completos e em andamento) e quantos são do Hospital do Homem e do Centro Cirúrgico;
- **Conformidade geral**: SIM de todas as respostas, com a meta de 80%;
- **Checklists 100% conformes**: completos sem nenhum NÃO.

Abas: **Visão geral** (lançamentos por mês, os 4 momentos, indicadores com menor conformidade, conformidade por unidade e a qualidade dos dados da planilha), **Indicadores** (cada pergunta por momento e por setor), **Mês a mês** e **Perfil cirúrgico** (frequência de SIM nas perguntas que descrevem o paciente, sem meta).

A Central não abre para o colaborador.

## Como carregar a planilha de respostas da Cirurgia Segura
Tela: /cirurgia-lancamentos
Para alimentar o site com os meses novos, use a planilha exportada do Google Forms ("LISTA DE VERIFICAÇÃO DE CIRURGIA SEGURA (respostas)", aba "Respostas ao formulário 1"). Quem tem acesso à Central da Cirurgia Segura (gestor ou administrador) ou à Distribuição do Monitoramento pode carregar; o assistente do site usa a mesma rota com a permissão da Distribuição.
1. Em Cirurgia Segura → Lançamentos (ou na Central), clique em **Carregar planilha**.
2. Escolha o arquivo .xlsx. O site faz um **ensaio** sem gravar nada e mostra, por mês, quantos checklists são **novos**, quantos **mudam** e quantos já estão **iguais**, além dos **avisos** com o número da linha.
3. Confira os avisos e clique em **Carregar**. Aparece "Planilha carregada".

Regras: mês fechado não entra (aviso "Mês fechado"); carregar o mesmo arquivo de novo só atualiza ou iguala, nunca duplica; checklist lançado na tela nunca é sobrescrito (aviso); o nome do paciente vira só as iniciais; assinaturas e responsável pela coleta mantêm o nome; data errada vira "Data digitada errada na planilha"; coluna sem pergunta correspondente no catálogo aparece como aviso e não é incorporada. As perguntas são ligadas pelo número do cabeçalho (1 a 26, mais 2.1 e 12.1). "UNIDADE CIRURGICA" é o setor (Hospital do Homem) e "UNIDADE HOSPITALAR" (1A, 1B, 1C, UTI cirúrgica) é a unidade de origem do paciente. "NÃO PREENCHIDO" (também "Não preenchido", "Nao informou" e "NÃO INFORMOU") numa pergunta conta como **NÃO**, por decisão do Douglas: é falha de preenchimento e o checklist deixa de ser 100% conforme (nas perguntas só de perfil, como a 4, o NÃO não entra na conformidade). O ensaio avisa, por linha, quais perguntas vieram assim ("Pergunta … veio NÃO PREENCHIDO na planilha; gravada como NÃO"). "NEGA" na pergunta 4 (alergia) é resposta preenchida e vale NÃO, igual a quando se marca na tela que o paciente não tem alergia, sem contar como falha. Na pergunta 15 (esterilização), que aparece em duas colunas, vale a primeira; a segunda só entra se a primeira estiver em branco.

## Como carregar a planilha anual da Cirurgia Segura ("CHECK LIST - CIRURGIA SEGURA 2026 JAN A DEZ")
Tela: /cirurgia-lancamentos
A mesma tela **Carregar planilha** aceita também a planilha anual do hospital, com uma aba por mês ("SET 2026", "OUT 2026"...). O site reconhece o formato sozinho: aba "Respostas ao formulário 1" é o Google Forms; abas "MMM AAAA" com o cabeçalho na linha 2 são a planilha anual.
Regras: a competência é o mês da aba (se a data do procedimento cair em outro mês, a linha fica na aba e aparece um aviso); linha sem REGISTRO e sem DATA DO PROCEDIMENTO é ignorada sem aviso; cada coluna vira um item do catálogo pela posição dentro do bloco Sign in, Time out ou Sign out (por isso "SÍTIO CIRÚRGICO" e "PROCEDIMENTO" repetidos caem no item certo de cada momento); "PACIENTE IGNORADO" é o item "Paciente ignorado"; as quatro colunas finais (condutor da lista, anestesista, cirurgião, enfermeira) viram as assinaturas do checklist, usadas no Boletim; "NÃO SE APLCIA" (erro de digitação) vale NÃO SE APLICA. O item "Nome do paciente confirmado" não tem coluna nesta planilha e fica em branco. O paciente fica só com as iniciais: vale "INICIAIS DO PACIENTE" e, se estiver vazia, o nome vira iniciais. SETOR "CENTRO CIRÚRGICO" é CC e "HOSPITAL DO HOMEM" é HH; UNIDADE é a unidade de origem.
Reimportar o mesmo arquivo não duplica; checklist lançado na tela nunca é sobrescrito; se já existe checklist vindo de planilha com o mesmo setor, registro e data do procedimento (por exemplo, do Forms), a linha conta como "igual" ou "muda", nunca como "novo"; mês fechado não entra.
**Escolher o setor:** se a planilha tiver mais de um setor, o ensaio mostra quantas linhas há em cada um e permite escolher, por exemplo, só o Centro Cirúrgico; as linhas dos outros setores são puladas, com o aviso "N linhas de HOSPITAL DO HOMEM puladas". Sem escolha, carrega todos.

## Como a planilha da Cirurgia Segura trata o formulário novo (desde agosto de 2026)
Tela: /cirurgia-lancamentos
A planilha aceita os dois formulários na mesma aba. No **formulário novo** (desde o fim de agosto de 2026), em que Registro, Data de nascimento e Data do procedimento vêm vazios, o mês do checklist é o da coluna **MES DA COLETA** (com o ano da **DATA COLETA**; se o mês estiver vazio, vale o mês da DATA COLETA), o registro vem de **REGISTRO 2** e a data do procedimento de **DATA DO PROCEDIMENTO 2**; se faltarem, o checklist é carregado sem registro e/ou sem data do procedimento. O formulário antigo continua como antes. A coluna "cirurgia de emergência" não é carregada.

## Como exportar a planilha do mês da Cirurgia Segura
Na Central da Cirurgia Segura (menu Cirurgia Segura → Central), clique em **Exportar planilha do mês**, escolha o **Mês** e clique em **Baixar planilha**. O arquivo traz todos os checklists de cirurgia do mês. Aparece "Planilha do mês baixada". Se der erro, a mensagem aparece na própria janela.

Os meses oferecidos são as competências que têm checklists (as mesmas dos filtros De e Até da Central). Como a Central não abre para o colaborador, a exportação é feita pelo gestor ou pelo administrador. Para ver os checklists um a um, use a tela Lançamentos.
