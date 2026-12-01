# Parto Seguro
Tela: /parto-seguro

## Para que serve o sistema Parto Seguro
O sistema **Parto Seguro** registra o checklist do parto cesáreo em cinco momentos e mostra a adesão. Ele tem três telas no menu:
- **Central**: indicadores de preenchimento e de conformidade (não abre para o colaborador);
- **Novo checklist**: preencher um checklist;
- **Lançamentos**: a lista de checklists (para o colaborador, aparece como **Meus lançamentos**).

Os dados vêm do formulário 2026 (importado) e dos checklists lançados no sistema. A meta de conformidade é **80%**.

## Quais são os momentos do checklist do Parto Seguro
Tela: /parto-checklist
O checklist do parto cesáreo (menu Parto Seguro → Novo checklist) tem a etapa **Dados do parto** ("Data e paciente") e cinco momentos:
1. **Sign in**: antes da anestesia;
2. **Time out**: antes da incisão;
3. **Sign out**: antes da saída da sala;
4. **Pós-parto**: recuperação pós-parto;
5. **Assinaturas**: assinaturas do checklist.

Há perguntas de SIM/NÃO, a estratificação de risco para perda sanguínea / HPP (Baixo, Médio ou Alto risco, no Sign in), as categorias profissionais presentes em sala e as assinaturas (condutor, enfermeira, anestesiologista, cirurgião). Perguntas marcadas "Registro do parto (não conta na conformidade)" só registram o que aconteceu.

## Como preencher um checklist do Parto Seguro
Tela: /parto-checklist
No menu Parto Seguro → Novo checklist:
1. Em **Dados do parto cesáreo**, confira a **Data do parto \*** (vem com a data de hoje; sem ela aparece "Informe a data do parto"). Opcionais: Data da coleta, Iniciais da paciente (ex.: M.S.A) e Registro.
2. Clique em **Salvar e ir para Sign in** e responda. Repita nos momentos seguintes. No Sign out ficam os campos "Quantificação da perda sanguínea (mL)" e "Perda sanguínea · IC".
3. No último momento, clique em **Concluir checklist**.

Ao salvar aparece "Checklist salvo". Ao concluir com itens vazios: "Salvo. Ainda há itens não preenchidos em: …". Completo: "Checklist concluído". O rodapé mostra "Salvo · X de Y itens preenchidos" ou "Checklist completo e salvo".

## O que é Preenchimento e Conformidade no Parto Seguro
O Parto Seguro mede duas coisas, no checklist e na Central:
- **Preenchimento** (Taxa de conformidade ao preenchimento) = itens respondidos ÷ total de itens do checklist × 100. Mede se o checklist foi preenchido.
- **Conformidade** (Conformidade das respostas) = SIM ÷ (SIM + NÃO) × 100, só nas perguntas que contam na conformidade. Mede se a resposta foi a esperada.

Um checklist é **100% preenchido** quando todos os itens têm resposta. Na lista, a situação pode ser 100% preenchidos, Preenchidos em parte ou Em branco. As cores comparam com a meta de 80%.

## Como usar a lista de Lançamentos do Parto Seguro
Tela: /parto-lancamentos
Em Parto Seguro → Lançamentos (ou Meus lançamentos, para o colaborador), cada checklist mostra competência, data do parto, paciente (iniciais), risco de HPP, quem coletou, o estado de cada momento, o preenchimento ("X de Y itens"), a conformidade e quantos NÃO teve.

Filtros: **Competência**, **Preenchimento** (Todos, 100% preenchidos, Preenchidos em parte, Em branco, Com algum NÃO), **Coletado por** e **Buscar** (iniciais, registro ou quem coletou). Clique no checklist para abrir; **Novo checklist** abre um em branco.

O colaborador vê e altera só os checklists que ele lançou; gestor e administrador alteram qualquer um.

## O que mostra a Central do Parto Seguro
Na **Central do Parto Seguro** (menu Parto Seguro → Central), escolha **De**, **Até** e **Coletado por**. O topo mostra:
- **Checklists lançados** (completos, em parte e em branco);
- **Taxa de conformidade ao preenchimento** (itens preenchidos de todos os checklists);
- **Conformidade das respostas** (SIM das respostas, meta de 80%);
- **Checklists 100% preenchidos**;
- **Perda sanguínea quantificada** (quantos partos com registro em mL, média e maior valor).

Abas: **Visão geral** (lançamentos por mês, momentos, itens menos preenchidos, menor conformidade, preenchimento de cada checklist e quem coletou), **Indicadores**, **Mês a mês** e **Equipe e registros** (risco de HPP, categorias presentes em sala, assinaturas e registros do parto). A Central não abre para o colaborador.

## Como exportar a planilha do mês do Parto Seguro
Na Central do Parto Seguro (menu Parto Seguro → Central), clique em **Exportar planilha do mês**, escolha o **Mês** e clique em **Baixar planilha**. A planilha traz os checklists do parto daquele mês. Aparece "Planilha do mês baixada". Se der erro, a mensagem aparece na própria janela.

Os meses oferecidos são as competências que têm checklists (as mesmas dos filtros De e Até da Central). Como a Central não abre para o colaborador, a exportação é feita pelo gestor ou pelo administrador. Para ver os checklists um a um, use a tela Lançamentos.

## Como carregar a planilha do Parto Seguro
Tela: /parto-lancamentos
Use a planilha exportada do Google Forms do Parto Seguro (primeira aba, cabeçalho na linha 1). Quem tem acesso à Central do Parto Seguro ou à Distribuição do Monitoramento pode carregar.
1. Clique em **Carregar planilha** e escolha o arquivo .xlsx. O site faz um **ensaio** sem gravar e mostra, por mês, quantos checklists são **novos**, **atualizados**, ficam **iguais** ou **não entram**, com os avisos ("N avisos (não impedem a carga)") por linha ou em "Títulos da planilha".
2. Confira e clique em **Carregar**. Aparece "Planilha carregada", com a frase "Se algo saiu errado, você pode desfazer esta carga em Cargas feitas e desfazer." Quando a Central ainda não tem nenhum checklist, ela mostra "Ainda não há checklists. Carregue a planilha para trazer os dados do mês.", com o botão **Carregar planilha** ali mesmo.
O mês é o da DATA DO PARTO; o nome vira só as iniciais. Recarregar o mesmo arquivo não duplica. Checklist lançado na tela nunca é sobrescrito, e checklist da planilha corrigido depois na tela também fica como está ("Checklist corrigido na tela depois da carga; mantido como está.", para correções a partir de 23/11/2026).

## Como ver o antes e depois ao carregar ou desfazer uma planilha do Parto Seguro
Tela: /parto-lancamentos
Antes de gravar, o site mostra o que muda em cada checklist. Nada é alterado enquanto você só olha.
- **Ao carregar**: quando a planilha vai atualizar checklists que já existem, aparece abaixo da tabela de meses o bloco recolhido "Ver o que muda em 4 checklists". Clique para abrir. Cada checklist vem num cartão com iniciais e data do parto ("M.S. · 05/10/2026") e a linha da planilha e, pergunta por pergunta, "Hoje: Não → Com a planilha: Sim". O valor novo vem em negrito, dentro de uma moldura; resposta vazia aparece como "em branco". Só aparecem as perguntas que mudam. Sem checklist atualizado, o bloco não aparece.
- **Ao desfazer** (Cargas feitas e desfazer → Desfazer): a janela "Desfazer esta carga?" tem "Ver como ficam os 4 checklists que voltam", com "Hoje: ... → Depois de desfazer: ...", e "Ver os 17 que serão apagados", com as iniciais e a data de cada um.
Registro e complementos escritos (alergia, tempo de jejum, intercorrência) não são mostrados: a linha diz "O conteúdo muda. Ele não é mostrado nesta lista." Cada lista mostra até 50 checklists; se houver mais, avisa "Mostrando os primeiros 50 de 120." O nome completo do paciente nunca aparece.
## Como desfazer uma carga de planilha do Parto Seguro
Tela: /parto-lancamentos
A lista de cargas fica no botão **Cargas feitas e desfazer**, ao lado de "Carregar planilha", na Central e em Lançamentos. Na aba **Cargas** cada carga gravada mostra arquivo, meses, quem carregou, quando e as contagens (novos, atualizados, iguais, não entraram). A carga mais recente que ainda vale tem o selo "Última carga" e a data aparece por extenso ("22 de novembro de 2026, às 14:05").
1. Clique em **Cargas feitas e desfazer** e, na aba **Cargas**, clique em **Desfazer** na carga errada.
2. A janela "Desfazer esta carga?" mostra, sem mudar nada ainda, frases como "Vai apagar 23 checklists que esta carga criou.", "4 checklists voltam ao que eram antes da carga.", "1 fica como está porque foi corrigido depois." e "1 já não existe (foi apagado depois).". Se a carga tem mais de um mês, vem também uma linha por mês. No fim: "Nada foi mudado ainda. Depois, você pode carregar a planilha de novo."
3. Clique em **Desfazer esta carga**. Aparece "Carga desfeita: 23 checklists apagados e 4 voltaram ao que eram." (as partes mudam conforme o caso). Para desistir, clique em **Voltar**.
Quem pode carregar pode desfazer. Uma carga já desfeita continua na lista, com o selo "Desfeita" e a linha "Desfeita por ... em ...", e não pode ser desfeita de novo. Tudo vai para a Auditoria com o número da carga.

## Como ensinar uma coluna nova da planilha do Parto Seguro
Tela: /parto-lancamentos
Se o formulário mudar o texto de uma pergunta, o ensaio mostra a seção "O sistema não conhece esta coluna" (ou "estas colunas"). Cada coluna aparece como "Coluna K: título", com até 3 exemplos ("Exemplos: SIM, NÃO"), só quando são respostas como SIM, NÃO ou risco; texto livre nunca aparece, só a indicação "e outros textos".
1. A seção das colunas aparece **antes** da tabela de meses, com fundo de aviso, e o botão principal fica desativado dizendo "Responda as 2 colunas acima" (ou "Responda a coluna acima") até cada coluna ter uma resposta. Em cada coluna, abra o seletor **Qual pergunta é a coluna K?** ("Escolha a pergunta…") e escolha a pergunta que ela alimenta, ou **Ignorar: não usar esta coluna**. No seletor aparecem primeiro as perguntas que a planilha costuma trazer e que não vieram; as demais ficam no fim, no grupo "Perguntas que a planilha não costuma trazer". Uma pergunta não recebe duas colunas.
2. O ensaio é refeito com a escolha ("Conferindo a planilha com a sua escolha…") e a própria linha confirma o efeito: "Vai para: Pulseira de identificação" ou "Não será usada".
3. Ao clicar em **Carregar**, a escolha é lembrada para as próximas cargas e a coluna aparece em "Reconhecidas porque foram ensinadas", no formato "Título → pergunta (por Fulano, em 22/11/2026)".
Depois de todas as respostas (ou quando não há coluna desconhecida), se uma pergunta que a planilha costuma trazer ficou sem coluna, o ensaio avisa: "A pergunta "..." vai ficar em branco nos 23 checklists."
Para ver ou esquecer o que foi lembrado, clique em **Cargas feitas e desfazer** e abra a aba **Colunas ensinadas**: **Esquecer** abre a confirmação "Esquecer esta coluna?", que diz "Os checklists já carregados não mudam. Na próxima carga o sistema volta a perguntar."; o aviso depois é "Coluna esquecida: ...". Fica na Auditoria. Carimbo, nome, registro e data do parto reconhecidos pelo título não podem ser trocados.

## Como apagar um mês do Parto Seguro
Tela: /parto-seguro
Só o **administrador** com essa permissão vê o botão.
1. Na Central, clique em **Apagar mês** (botão discreto, afastado de "Carregar planilha" e "Cargas feitas e desfazer"). A janela "Apagar um mês do Parto Seguro" abre com o aviso "Se o problema é uma planilha carregada errada, use Cargas feitas e desfazer: escolha a carga e toque em Desfazer; apaga só o que aquela carga trouxe." e o botão **Abrir Cargas feitas e desfazer**, que fecha esta janela e abre a lista de cargas. A janela já começa no mês "Até" escolhido nos filtros da Central; dá para trocar o **Mês** dentro dela.
2. O site mostra uma frase como "Vai apagar 35 checklists de outubro de 2026: 30 vieram da planilha, 5 foram lançados na tela; 28 completos, 4 em parte, 3 em branco." Se não houver nada, diz "Não há checklists de ... para apagar." Quando há checklists lançados na tela, vem uma linha própria: "5 checklists foram lançados na tela e não voltam ao recarregar a planilha."
3. Digite o mês por extenso, como aparece em negrito ao lado de "Para confirmar, digite" (por exemplo **outubro de 2026**; maiúsculas, acentos e espaços a mais não atrapalham). Se o texto não conferir, aparece "Ainda não confere. Digite outubro de 2026, como está em negrito." O botão fica ativo e diz "Apagar outubro de 2026". Clique nele.
Aparece "Outubro de 2026 apagado: 35 checklists. Uma cópia foi guardada." Antes de apagar, o site guarda uma cópia dos checklists (não há botão para trazer de volta; a recuperação é pedida ao suporte). A ação vai para a Auditoria com o mês e a quantidade.

## Como abrir direto a janela de carregar, de cargas feitas ou de apagar mês do Parto Seguro
Tela: /parto-lancamentos
Quem pede ajuda pelo chat recebe um link que já abre a janela certa; o mesmo vale para quem guarda o endereço. Na Central e em Lançamentos: `/parto-lancamentos?carregar=1` e `/parto-seguro?carregar=1` abrem **Carregar planilha**; `?acao=cargas` abre **Cargas feitas e desfazer**. Só na Central: `/parto-seguro?acao=apagar-mes&mes=2026-10` abre **Apagar mês** já no mês pedido. Quem não pode carregar ou apagar (colaboradora, ou gestor sem a permissão de apagar mês) vê a tela normal, sem a janela. Depois de abrir, o endereço é limpo, então apertar F5 não abre a janela de novo. Em **Lançamentos**, o administrador com a permissão vê o link discreto **Apagar um mês**, que leva à Central com a janela já aberta. Lançamentos sem nenhum checklist mostra "Ainda não há checklists" com o botão **Carregar planilha** e o link **Novo checklist**; a colaboradora vê "Você ainda não lançou checklists" com o botão **Novo checklist**.

## O checklist ficou aberto sem salvar: o rascunho no aparelho do Parto Seguro
Tela: /parto-checklist
Enquanto a pessoa preenche, o sistema guarda um rascunho neste aparelho (no navegador, por usuário e por checklist), então fechar a aba, recarregar a página ou perder a internet não apaga o que foi marcado. Quando a pessoa abre o mesmo checklist de novo, aparece "Rascunho de 01/12 14:32 recuperado" com o botão **Descartar** (volta ao que está salvo no servidor). No rodapé, "Alterações não salvas · guardadas neste aparelho" mostra que o rascunho existe. Salvar com sucesso apaga o rascunho; sair da tela escolhendo "Sair sem salvar" também. Se o salvar falhar por falta de internet, a mensagem diz que as respostas ficam guardadas neste aparelho: é só tocar em **Salvar** de novo quando a rede voltar (o envio continua exigindo internet). O rascunho guarda só as iniciais do paciente; o número do registro não é guardado, e precisa ser digitado de novo se o rascunho for recuperado. Quem lança no tablet não vê a letra da coluna da planilha (como "coluna H") sob cada pergunta; ela aparece só para gestor e administrador, que conferem a planilha.
