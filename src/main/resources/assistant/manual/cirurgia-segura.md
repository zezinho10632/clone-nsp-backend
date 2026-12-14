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

Só entram as perguntas marcadas "Conta na conformidade" e que se aplicam (as condicionais só contam quando aparecem). NÃO SE APLICA não entra. **Até outubro de 2026:** perguntas em branco também não entram e a conformidade é SIM ÷ (SIM + NÃO). **De novembro de 2026 em diante:** pergunta que existe no formulário e ficou em branco, ou "NÃO PREENCHIDO" na planilha, conta como **Não preenchido** (contado à parte, não vira NÃO) e entra no total como falha: conformidade = SIM ÷ (total − NÃO SE APLICA). **Pergunta que não existe na planilha de origem fica fora da conta**: no checklist carregado da planilha do Google Forms contam só as perguntas que essa planilha traz (as numeradas de 1 a 26, mais 2.1 e 12.1, as assinaturas e as colunas que você ensinou); acesso venoso, OPME, equipamento anestésico, medicações e leito, por exemplo, em branco ficam fora, como até outubro. Na planilha anual contam só as perguntas que ela lê. No checklist lançado na tela contam todas as perguntas que se aplicam (em branco = Não preenchido). Pergunta condicional só conta quando a anterior é SIM. A exportação do mês escreve "NÃO PREENCHIDO" só onde a conta também o conta. Exemplo: 25 perguntas, 6 NÃO SE APLICA e 18 SIM dão 18 ÷ 19 = 94,7%. Um checklist com Não preenchido não é 100%. A Central mostra a coluna "Não preenchido" ao lado de SIM, NÃO e Não se aplica. Perguntas marcadas "Perfil do procedimento (não conta na conformidade)" só descrevem o caso.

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
2. Escolha o arquivo .xlsx. O site faz um **ensaio** sem gravar nada e mostra, por mês, quantos checklists são **novos**, quantos são **atualizados**, quantos já estão **iguais** e quantos **não entram**, além dos **avisos** ("N avisos (não impedem a carga)") com o número da linha ou "Títulos da planilha".
3. Confira os avisos e clique em **Carregar**. Aparece "Planilha carregada", com a frase "Se algo saiu errado, você pode desfazer esta carga em Cargas feitas e desfazer." Quando a Central ainda não tem nenhum checklist, ela mostra "Ainda não há checklists. Carregue a planilha para trazer os dados do mês.", com o botão **Carregar planilha** ali mesmo.

## Regras da carga da planilha de respostas da Cirurgia Segura
Tela: /cirurgia-lancamentos
Regras ao carregar a planilha de respostas: mês fechado não entra (aviso "Mês fechado"); carregar o mesmo arquivo de novo só atualiza ou iguala, nunca duplica; checklist lançado na tela nunca é sobrescrito (aviso); o nome do paciente vira só as iniciais; assinaturas e responsável pela coleta mantêm o nome; data errada vira "Data digitada errada na planilha"; coluna que o sistema não conhece aparece na seção "O sistema não conhece estas colunas" (veja "Como ensinar uma coluna nova"), e a carga só é liberada depois de responder cada uma; os avisos citam a coluna pela letra, por exemplo "Coluna Y repete a pergunta 15. O sistema usa a primeira e só olha esta quando a primeira está vazia. Não precisa fazer nada." As perguntas são ligadas pelo número do cabeçalho (1 a 26, mais 2.1 e 12.1). "UNIDADE CIRURGICA" é o setor (Hospital do Homem) e "UNIDADE HOSPITALAR" (1A, 1B, 1C, UTI cirúrgica) é a unidade de origem do paciente. "NÃO PREENCHIDO" (também "Não preenchido", "Nao informou" e "NÃO INFORMOU") numa pergunta conta como **NÃO** nos meses até outubro de 2026 (de novembro em diante vale a regra acima, como Não preenchido), por decisão do Douglas: é falha de preenchimento e o checklist deixa de ser 100% conforme (nas perguntas só de perfil, como a 4, o NÃO não entra na conformidade). O ensaio avisa, por linha, quais perguntas vieram assim ("Pergunta … veio NÃO PREENCHIDO na planilha; gravada como NÃO"). "NEGA" na pergunta 4 (alergia) é resposta preenchida e vale NÃO, igual a quando se marca na tela que o paciente não tem alergia, sem contar como falha. Na pergunta 15 (esterilização), que aparece em duas colunas, vale a primeira; a segunda só entra se a primeira estiver em branco.

## Como ver o antes e depois ao carregar ou desfazer uma planilha da Cirurgia Segura
Tela: /cirurgia-lancamentos
Antes de gravar, o site mostra o que muda em cada checklist. Nada é alterado enquanto você só olha.
- **Ao carregar**: quando a planilha vai atualizar checklists que já existem, aparece abaixo da tabela de meses o bloco recolhido "Ver o que muda em 4 checklists". Clique para abrir. Cada checklist vem num cartão com iniciais, data do procedimento e setor ("R.S. · 14/10/2026 · Centro Cirúrgico"), a unidade e a linha da planilha e, pergunta por pergunta, "Hoje: Não → Com a planilha: Sim". O valor novo vem em negrito, dentro de uma moldura; resposta vazia aparece como "em branco". Só aparecem as perguntas que mudam. Sem checklist atualizado, o bloco não aparece.
- **Ao desfazer** (Cargas feitas e desfazer → Desfazer): a janela "Desfazer esta carga?" tem "Ver como ficam os 4 checklists que voltam", com "Hoje: ... → Depois de desfazer: ...", e "Ver os 17 que serão apagados", com as iniciais e a data de cada um.
Registro, datas erradas da planilha e nomes das assinaturas não são mostrados: a linha diz "O conteúdo muda. Ele não é mostrado nesta lista." Cada lista mostra até 50 checklists; se houver mais, avisa "Mostrando os primeiros 50 de 120." O nome completo do paciente nunca aparece.
## Como carregar a planilha anual da Cirurgia Segura ("CHECK LIST - CIRURGIA SEGURA 2026 JAN A DEZ")
Tela: /cirurgia-lancamentos
A mesma tela **Carregar planilha** aceita também a planilha anual do hospital, com uma aba por mês ("SET 2026", "OUT 2026"...). O site reconhece o formato sozinho: aba "Respostas ao formulário 1" é o Google Forms; abas "MMM AAAA" com o cabeçalho na linha 2 são a planilha anual.
Regras: a competência é o mês da aba (se a data do procedimento cair em outro mês, a linha fica na aba e aparece um aviso); linha sem REGISTRO e sem DATA DO PROCEDIMENTO é ignorada sem aviso; cada coluna vira um item do catálogo pela posição dentro do bloco Sign in, Time out ou Sign out (por isso "SÍTIO CIRÚRGICO" e "PROCEDIMENTO" repetidos caem no item certo de cada momento); "PACIENTE IGNORADO" é o item "Paciente ignorado"; as quatro colunas finais (condutor da lista, anestesista, cirurgião, enfermeira) viram as assinaturas do checklist, usadas no Boletim; "NÃO SE APLCIA" (erro de digitação) vale NÃO SE APLICA. O item "Nome do paciente confirmado" não tem coluna nesta planilha e fica em branco. O paciente fica só com as iniciais: vale "INICIAIS DO PACIENTE" e, se estiver vazia, o nome vira iniciais. SETOR "CENTRO CIRÚRGICO" é CC e "HOSPITAL DO HOMEM" é HH; UNIDADE é a unidade de origem.
Reimportar o mesmo arquivo não duplica; checklist lançado na tela nunca é sobrescrito; se já existe checklist vindo de planilha com o mesmo setor, registro e data do procedimento (por exemplo, do Forms), a linha conta como "igual" ou "atualizado", nunca como "novo"; mês fechado não entra.
**Escolher o setor:** se a planilha tiver mais de um setor, o ensaio mostra quantas linhas há em cada um e permite escolher, por exemplo, só o Centro Cirúrgico; as linhas dos outros setores são puladas, com o aviso "N linhas de HOSPITAL DO HOMEM puladas". Sem escolha, carrega todos.

## Como desfazer uma carga de planilha da Cirurgia Segura
Tela: /cirurgia-lancamentos
A lista de cargas fica no botão **Cargas feitas e desfazer**, ao lado de "Carregar planilha", na Central e em Lançamentos. Cada carga gravada (o ensaio não conta) aparece na aba **Cargas**: arquivo, meses, setor (quando a carga foi de um só), quem carregou, quando e quantos checklists foram novos, atualizados, ficaram iguais ou não entraram. A carga mais recente que ainda vale tem o selo "Última carga" e a data aparece por extenso ("22 de novembro de 2026, às 14:05"), para distinguir duas cargas do mesmo arquivo. Quem pode carregar pode desfazer.
1. Clique em **Cargas feitas e desfazer** e, na aba **Cargas**, clique em **Desfazer** na carga errada.
2. A janela "Desfazer esta carga?" mostra, sem mudar nada ainda, frases como "Vai apagar 23 checklists que esta carga criou.", "4 checklists voltam ao que eram antes da carga.", "1 fica como está porque foi corrigido depois.", "1 fica como está porque o mês está fechado." e "1 já não existe (foi apagado depois).". Se a carga tem mais de um mês, vem também uma linha por mês. No fim: "Nada foi mudado ainda. Depois, você pode carregar a planilha de novo."
3. Clique em **Desfazer esta carga**. Aparece o aviso "Carga desfeita: 23 checklists apagados e 4 voltaram ao que eram." (as partes mudam conforme o caso). Para desistir, clique em **Voltar**.
Ficam como estão: o checklist que mudou depois da carga (corrigido na tela ou por outra carga) e o checklist de mês fechado. "Já não existe" é o que foi apagado depois (por exemplo, com Apagar mês). Uma carga já desfeita continua na lista, com o selo "Desfeita" e a linha "Desfeita por ... em ...", e não pode ser desfeita de novo. Desfazer vai para a Auditoria com o número da carga e as contagens.
Recarregar a planilha não desfaz correções da tela: o checklist que veio da planilha e depois foi corrigido na tela fica como está, com o aviso "Checklist corrigido na tela depois da carga; mantido como está." (vale para correções feitas a partir de 23/11/2026).

## Como ensinar uma coluna nova da planilha da Cirurgia Segura
Tela: /cirurgia-lancamentos
Quando o Google Forms ganha ou renomeia uma pergunta, o ensaio mostra a seção "O sistema não conhece esta coluna" (ou "estas colunas"). Cada coluna aparece como "Coluna K: título", com até 3 exemplos ("Exemplos: SIM, NÃO"), só quando são respostas como SIM, NÃO, NÃO SE APLICA ou NÃO PREENCHIDO; texto livre nunca aparece, só a indicação "e outros textos".
1. A seção das colunas aparece **antes** da tabela de meses, com fundo de aviso, e o botão principal fica desativado dizendo "Responda as 2 colunas acima" (ou "Responda a coluna acima") até cada coluna ter uma resposta. Em cada coluna, abra o seletor **Qual pergunta é a coluna K?** ("Escolha a pergunta…") e escolha a pergunta que ela alimenta, ou **Ignorar: não usar esta coluna**. No seletor aparecem primeiro as perguntas que a planilha costuma trazer e que não vieram; as demais ficam no fim, no grupo "Perguntas que a planilha não costuma trazer". Uma pergunta não recebe duas colunas.
2. O ensaio é refeito com a escolha ("Conferindo a planilha com a sua escolha…") e a própria linha confirma o efeito: "Vai para: 4. Alergia ou reação conhecida" ou "Não será usada".
3. Ao clicar em **Carregar**, a escolha é lembrada: nas próximas cargas a coluna é reconhecida sozinha e aparece em "Reconhecidas porque foram ensinadas", no formato "Título → pergunta (por Fulano, em 22/11/2026)". A coluna desconhecida não aparece repetida na lista de avisos.
Depois de todas as respostas (ou quando não há coluna desconhecida), se uma pergunta que a planilha costuma trazer ficou sem coluna, o ensaio avisa: "A pergunta "4. ..." vai ficar em branco nos 23 checklists."
Para ver ou esquecer o que foi lembrado, clique em **Cargas feitas e desfazer** e abra a aba **Colunas ensinadas**: cada linha mostra "título → pergunta" e "Ensinada por ... em ..." com a data por extenso ("23 de novembro de 2026, às 14:05"). **Esquecer** abre a confirmação "Esquecer esta coluna?", que diz "Os checklists já carregados não mudam. Na próxima carga o sistema volta a perguntar."; o aviso depois é "Coluna esquecida: ...". Fica na Auditoria. Isso vale para a planilha do Google Forms. A planilha anual é lida pela posição das colunas: ela mostra as colunas desconhecidas, com a frase "Esta planilha é lida pela posição das colunas, então não dá para ensinar", e não aceita ensinar; nela a carga não fica bloqueada e as colunas desconhecidas ficam de fora, com um aviso como "SET 2026: coluna AB não é de nenhuma pergunta do checklist e fica de fora da carga."

## Como apagar um mês da Cirurgia Segura
Tela: /cirurgia-segura
Só o **administrador** com essa permissão vê o botão. Serve para recarregar um mês inteiro do zero, no lugar das antigas correções feitas por migration.
1. Na Central, clique em **Apagar mês** (botão discreto, afastado de "Carregar planilha" e "Cargas feitas e desfazer"). A janela "Apagar um mês da Cirurgia Segura" abre com o aviso "Se o problema é uma planilha carregada errada, use Cargas feitas e desfazer: escolha a carga e toque em Desfazer; apaga só o que aquela carga trouxe." e o botão **Abrir Cargas feitas e desfazer**, que fecha esta janela e abre a lista de cargas. A janela já começa no mês "Até" e no setor escolhidos nos filtros da Central; dá para trocar o **Mês** e o **Setor** (Os dois setores, Hospital do Homem ou Centro Cirúrgico) dentro da janela.
2. O site conta e mostra uma frase como "Vai apagar 35 checklists de outubro de 2026 (Centro Cirúrgico): 30 vieram da planilha, 5 foram lançados na tela; 28 completos, 7 ainda incompletos (em andamento)." Se não houver nada, diz "Não há checklists de ... para apagar." Quando há checklists lançados na tela, vem uma linha própria: "5 checklists foram lançados na tela e não voltam ao recarregar a planilha."
3. Digite o mês por extenso, como aparece em negrito ao lado de "Para confirmar, digite" (por exemplo **outubro de 2026**; maiúsculas, acentos e espaços a mais não atrapalham). Se o texto não conferir, aparece "Ainda não confere. Digite outubro de 2026, como está em negrito." O botão fica ativo e diz "Apagar outubro de 2026". Clique nele.
Aparece o aviso "Outubro de 2026 (Centro Cirúrgico) apagado: 35 checklists. Uma cópia foi guardada." Antes de apagar, o site guarda uma cópia de todos os checklists apagados (não há botão para trazer de volta; a recuperação é pedida ao suporte). A ação vai para a Auditoria com o mês, o setor e a quantidade. Cargas antigas daquele mês passam a contar esses checklists como "já não existem" no Desfazer.

## Como apagar um checklist só da Cirurgia Segura

Só o administrador (a mesma permissão do Apagar mês). Em Lançamentos, na linha do checklist, clique em "Apagar este checklist". Na janela "Apagar o checklist de <iniciais>, <data>, <setor>? Uma cópia é guardada, mas não há botão para trazer de volta.", clique em "Apagar" (ou "Cancelar" para desistir). Aparece "Checklist apagado." e a linha some da lista. Antes de apagar, o site guarda uma cópia; a recuperação é pedida ao suporte. Se o mês do setor estiver fechado, o site recusa e explica o motivo. A ação vai para a Auditoria com o código do checklist, o mês e o setor, sem iniciais nem registro do paciente. Para apagar o mês inteiro, use Apagar mês, na Central.

## Como a planilha da Cirurgia Segura trata o formulário novo (desde agosto de 2026)
Tela: /cirurgia-lancamentos
A planilha aceita os dois formulários na mesma aba. No **formulário novo** (desde o fim de agosto de 2026), em que Registro, Data de nascimento e Data do procedimento vêm vazios, o mês do checklist é o da coluna **MES DA COLETA** (com o ano da **DATA COLETA**; se o mês estiver vazio, vale o mês da DATA COLETA), o registro vem de **REGISTRO 2** e a data do procedimento de **DATA DO PROCEDIMENTO 2**; se faltarem, o checklist é carregado sem registro e/ou sem data do procedimento. O formulário antigo continua como antes. A coluna "cirurgia de emergência" não é carregada.

## Como exportar a planilha do mês da Cirurgia Segura
Na Central da Cirurgia Segura (menu Cirurgia Segura → Central), clique em **Exportar planilha do mês**, escolha o **Mês** e clique em **Baixar planilha**. O arquivo traz todos os checklists de cirurgia do mês. Aparece "Planilha do mês baixada". Se der erro, a mensagem aparece na própria janela.

Os meses oferecidos são as competências que têm checklists (as mesmas dos filtros De e Até da Central). Como a Central não abre para o colaborador, a exportação é feita pelo gestor ou pelo administrador. Para ver os checklists um a um, use a tela Lançamentos.

## Como abrir direto a janela de carregar, de cargas feitas ou de apagar mês da Cirurgia Segura
Tela: /cirurgia-lancamentos
Quem pede ajuda pelo chat recebe um link que já abre a janela certa; o mesmo vale para quem guarda o endereço. Na Central e em Lançamentos: `/cirurgia-lancamentos?carregar=1` e `/cirurgia-segura?carregar=1` abrem **Carregar planilha**; `?acao=cargas` abre **Cargas feitas e desfazer**. Só na Central: `/cirurgia-segura?acao=apagar-mes&mes=2026-10` abre **Apagar mês** já no mês pedido (e `&setor=HH` ou `&setor=CC` escolhe o setor). Quem não pode carregar ou apagar (colaboradora, ou gestor sem a permissão de apagar mês) vê a tela normal, sem a janela. Depois de abrir, o endereço é limpo, então apertar F5 não abre a janela de novo. Em **Lançamentos**, o administrador com a permissão vê o link discreto **Apagar um mês**, que leva à Central com a janela já aberta. Lançamentos sem nenhum checklist mostra "Ainda não há checklists" com o botão **Carregar planilha** e o link **Novo checklist**; a colaboradora vê "Você ainda não lançou checklists" com o botão **Novo checklist**.

## O checklist ficou aberto sem salvar: o rascunho no aparelho da Cirurgia Segura
Tela: /cirurgia-checklist
Enquanto a pessoa preenche, o sistema guarda um rascunho neste aparelho (no navegador, por usuário e por checklist), então fechar a aba, recarregar a página ou perder a internet não apaga o que foi marcado. Quando a pessoa abre o mesmo checklist de novo, aparece "Rascunho de 01/12 14:32 recuperado" com o botão **Descartar** (volta ao que está salvo no servidor). No rodapé, "Alterações não salvas · guardadas neste aparelho" mostra que o rascunho existe. Salvar com sucesso apaga o rascunho; sair da tela escolhendo "Sair sem salvar" também. Se o salvar falhar por falta de internet, a mensagem diz que as respostas ficam guardadas neste aparelho: é só tocar em **Salvar** de novo quando a rede voltar (o envio continua exigindo internet). O rascunho guarda só as iniciais do paciente; o número do registro não é guardado, e precisa ser digitado de novo se o rascunho for recuperado. Quem lança no tablet não vê a letra da coluna da planilha (como "coluna H") sob cada pergunta; ela aparece só para gestor e administrador, que conferem a planilha.
