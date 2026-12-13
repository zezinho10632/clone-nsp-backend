# Carregar planilha mensal do Dashboard
Tela: /spreadsheet-import

## Para que serve a tela Carregar planilha
A tela **Carregar planilha** (menu Dashboard → Carregar planilha) importa a **planilha mensal** com Notificações, Metas, Risco de Queda, Risco de LPP e Eventos Adversos de todas as unidades, num único arquivo .xlsx. Nenhuma aba é obrigatória: quem carrega escolhe quais abas entram (hoje, em geral, só Notificações e Eventos Adversos, porque metas e riscos vêm do monitoramento). Os dados entram nas telas Notificações e Indicadores e aparecem no Dashboard e na Série Histórica.

Cada aba é opcional: dá para mandar só **NOTIFICAÇÕES** e **EVENTOS ADVERSOS** (metas e riscos agora vêm do monitoramento). Na Revisão, o quadro **O que carregar desta planilha** mostra as cinco abas e deixa escolher quais entram (veja "Como escolher quais abas da planilha carregar").

A importação tem quatro passos: **Upload**, **Revisão**, **Conferência** e **Resultado**. Nada é gravado antes da conferência final.

Esta tela é diferente do botão "Carregar planilha" da Distribuição do monitoramento, que carrega a planilha preenchida no tablet.

## Como escolher quais abas da planilha carregar
Tela: /spreadsheet-import
Posso carregar só notificações e eventos adversos? Sim. A planilha do mês pode ter só as abas que você for carregar (por exemplo **NOTIFICAÇÕES** e **EVENTOS ADVERSOS**); o modelo para baixar continua com as cinco abas. Aba que não existe, ou que ficou só com os títulos, é deixada de lado sem erro. Só é recusado o arquivo sem dado em nenhuma aba ("A planilha não tem dados em nenhuma das abas NOTIFICAÇÕES, METAS, RISCO QUEDA, RISCO LP ou EVENTOS ADVERSOS.").

No passo **Revisão**, no alto, o quadro **O que carregar desta planilha** tem uma linha por aba (NOTIFICAÇÕES, METAS, RISCO QUEDA, RISCO LP e EVENTOS ADVERSOS):
- **Com dados**: tem uma caixa para marcar ou desmarcar. Desmarque para deixar a aba de fora desta carga.
- **Com problema**: aparece desmarcada e sem poder marcar, com o problema (por exemplo "METAS, linha 5, coluna C: o valor "abc" não é um número.") e a dica "Corrija na planilha e carregue de novo para incluir esta aba".
- **Não veio nesta planilha**: a aba não existe no arquivo ou está sem dados; fica em cinza.

O botão **Aceitar todas** marca todas as abas com dados (menos as com problema); ele não aparece quando não há nada a marcar. Pelo menos uma aba precisa ficar marcada. Ao marcar ou desmarcar, a revisão se atualiza sozinha em seguida ("Atualizando a revisão com as abas marcadas…"): setores, pendências, avisos e totais passam a contar só as abas marcadas. A **Conferência** diz em uma linha quais abas serão gravadas ("Serão gravadas as abas NOTIFICAÇÕES e EVENTOS ADVERSOS."), e no **Resultado** as abas que ficaram de fora aparecem como **não carregada**. As abas desmarcadas não mudam nada no site.

## Como carregar a planilha quando uma aba tem problema
Tela: /spreadsheet-import
No primeiro passo (**Enviar arquivo**, o Upload), a planilha é lida com todas as abas que têm dados. Se uma delas tem problema (número errado, coluna que falta), aparece "Não consegui ler a planilha. Problema na aba METAS: …" com o que corrigir e o botão **Carregar sem a aba METAS** (com o nome da aba que deu problema). Ele lê a planilha de novo sem essa aba; as outras seguem normalmente. Se a nova leitura achar problema em outra aba, aparece o mesmo botão para ela, por exemplo **Carregar sem a aba RISCO QUEDA**, e as duas ficam de fora. Quando a aba com problema é a única com dados, não há o botão: corrija a planilha e carregue de novo. Na Revisão, a aba deixada de fora aparece no quadro **O que carregar desta planilha** como "Com problema". Para incluí-la, corrija na planilha e carregue o arquivo de novo.

## Como carregar a planilha mensal passo a passo
No menu Dashboard → Carregar planilha:
1. **Upload**: escolha o **Mês de referência**, confira o **Ano** e arraste o arquivo .xlsx para a área indicada ou clique em "Clique para selecionar". Clique em **Continuar**. A tela mostra "Analisando a planilha…".
2. **Revisão**: no quadro **O que carregar desta planilha**, confira quais abas entram. Depois confira o que vai mudar e resolva as pendências (setores, classificações, categorias e períodos). Clique em **Avançar para conferência**.
3. **Conferência**: confira quais abas serão gravadas e os totais, e clique em **Confirmar e Enviar**.
4. **Resultado**: veja quantos lançamentos foram enviados. Clique em **Ver em Notificações** ou em **Carregar outro arquivo**. Se algo ficou de fora, cada item vem com a causa em uma frase e um botão **Corrigir** que abre a tela certa (Cadastros com o nome buscado, Indicadores ou Notificações do setor e do mês, Períodos).

Se sair da tela no meio, o sistema pergunta "Sair agora descarta a planilha carregada. Deseja sair?".

## Quais arquivos a tela Carregar planilha aceita
Na tela Carregar planilha (menu Dashboard → Carregar planilha), o arquivo precisa ser **.xlsx** e ter no máximo **10 MB**. Mensagens:
- "Selecione um arquivo .xlsx.": o arquivo tem outro formato (por exemplo .xls, .csv ou PDF). Abra no Excel e salve como .xlsx.
- "O arquivo está vazio.".
- "O arquivo passa de 10 MB.".
- "Informe um ano entre 2000 e 2100.".

Se a análise falhar, a tela mostra **"Não consegui ler a planilha."**, o motivo (com a aba, a linha e a coluna, por exemplo "METAS, linha 5, coluna C: o valor "abc" não é um número") e o que fazer: confirmar o título da coluna, a aba, corrigir a célula no Excel, abrir o período em Cadastros, ou, quando o arquivo é a lista do ano, usar a opção **Lista do ano** (botão no próprio aviso). Quando o problema é de uma aba e há outras com dados, o aviso traz o botão **Carregar sem a aba X**. O botão Continuar fica desabilitado até um arquivo válido ser escolhido.

## Como ler a revisão Da planilha para o site
No passo **Revisão** da tela Carregar planilha, o quadro **Da planilha para o site** mostra cada valor com:
- **Unidade** e **Indicador** (com o bloco: Notificações, Metas, Risco de Queda, Risco de LPP ou Eventos Adversos);
- **Na planilha**: a célula de onde o valor saiu;
- **No site hoje** e **Vai ficar**;
- **Situação**: **Muda**, **Novo**, **Igual** ou **Não entra** (com o motivo, por exemplo "Bloco incompleto na planilha: não entra" ou "Vazio na planilha").

Use os botões Mudam, Novos, Não entram, Iguais e Todos, e os filtros **Unidade** e **Bloco**, para focar no que interessa. No topo, os totais mostram **Setores resolvidos**, **Pendentes de revisão** e **Já existem — serão sobrescritos**. Em "Ver por unidade" dá para abrir cada setor e ver os valores extraídos de cada bloco.

## Como resolver setores, classificações e categorias não encontrados
No passo **Revisão** da tela Carregar planilha aparecem as pendências:
- **Classificações e categorias não mapeadas**: o nome da planilha não existe no cadastro. Clique em **Criar e resolver** para cadastrar e atualizar a revisão.
- **Setores da planilha sem cadastro**: setores que receberam notificações mas não existem em Setores. A linha mostra quantas notificações ficam de fora. Clique em **Criar e resolver** para os que você quer acompanhar; os demais podem ficar de fora.
- **Setores que notificaram e não estão no cadastro**: aparecem só como setor notificador; as notificações deles já contam para a unidade notificada. Use **Cadastrar setor** só se quiser acompanhá-los no painel.

Se uma criação falhar, o erro aparece na linha e o botão vira **Tentar novamente**.

## O que fazer com Períodos faltantes na importação
No passo **Revisão** da tela Carregar planilha, a seção **Períodos faltantes** lista os setores reconhecidos que ainda não têm período para o mês e o ano escolhidos. Sem o período, os indicadores e as notificações desses setores não são criados nem sobrescritos.

Clique em **Criar períodos faltantes** para criar o mês para esses setores de uma vez. A revisão é atualizada em seguida.

Na lista "Ver por unidade", um setor nessa situação aparece com o selo "Sem período criado neste mês"; um setor não reconhecido aparece com "Setor não reconhecido". Se o período existe mas está fechado, reabra-o em Cadastros Gerais → Períodos antes de importar.

## O que a conferência final mostra antes de enviar
No passo **Conferência** da tela Carregar planilha ("Conferência final — mês de ano"), aparecem o nome do arquivo e:
- **Registros que serão sobrescritos**;
- **Setores que serão gravados** (X de Y);
- **Total de notificações**, **Casos de eventos adversos** e **Notificações de eventos adversos** (só das abas que entram);
- **Média das metas no mês**, meta por meta, e a média geral (só quando a aba METAS entra).

Antes do botão, a conferência **avisa sem bloquear** quando: os níveis de risco de queda ou de LPP de uma unidade não somam 100% (com 1 ponto de folga); o total de notificações não bate com a soma das descrições; ou o mês que a planilha parece ter é diferente do mês escolhido. Você decide se grava assim mesmo. Se o botão está cinza, o motivo aparece logo abaixo dele.

A conferência diz em uma linha quais abas serão gravadas. A gravação é feita de uma vez: ou todas as abas marcadas entram, ou nenhuma. As abas que ficaram de fora não mudam nada. Registros já existentes neste mês são atualizados.

Se ainda há itens não mapeados, marque a caixa que diz que você pode continuar e enviar apenas o que foi resolvido, ou volte em **Voltar à revisão**. Depois clique em **Confirmar e Enviar**.

## O que acontece quando a importação dá erro ou termina
Na tela Carregar planilha, se o envio falhar, aparece a mensagem de erro seguida de "**Nada foi gravado.**": nenhum dado do arquivo entrou, então é seguro corrigir e enviar de novo.

Quando dá certo, o passo **Resultado** mostra "Carga feita" (ou "Carga feita, com itens que ficaram de fora"), o total de "lançamentos enviados" e de "pendência(s)", e cada bloco (Notificações, Metas, Risco de Queda, Risco de LPP, Eventos Adversos) com quantos foram enviados e quantos ficaram pendentes. A aba que não entrou nesta carga aparece como **não carregada**.

Importar de novo a planilha do mesmo mês atualiza os registros existentes desse mês em vez de criar outros. A importação fica registrada na Auditoria como "Importação de planilha".

## Como carregar a lista de notificações do ano pelo assistente
A **lista de notificações** é a planilha do NQSP com **uma linha por notificação** e a coluna **MÊS** (por exemplo "NOTIFICAÇÃO 2025.xlsx", com janeiro a setembro numa aba só). Ela não é a planilha mensal: não tem abas de metas nem de eventos adversos. Quem carrega é o **assistente** (botão redondo no canto da tela), e é preciso poder abrir a tela Carregar planilha.

Passo a passo:
1. Abra o assistente e clique no **clipe** ao lado da caixa de texto. Escolha o arquivo .xlsx.
2. O assistente diz o que a lista traz (quantas notificações, meses e ano) e pergunta o que não reconheceu:
   - o **ano**, quando o nome do arquivo não diz;
   - a **unidade** de cada nome sem par certo no cadastro. Exemplo: "2 A" pode ser 2A - GASTRO ou 2A ONCOHEMATO. Ele mostra a regra do sistema antigo ("ENFERMARIA 2 A" era a 2A Hemato, hoje 2A ONCOHEMATO) e espera você confirmar;
   - **categorias e classificações** fora do cadastro (ex.: "OUTRAS CATEGORIAS", parecida com "OUTRAS CATEGORIAS PROFISSIONAIS"), que você pode apontar para uma do cadastro ou deixar de fora;
   - se as **descrições** entram como estão na planilha.
3. Responda na conversa ("o 2 A é a oncohemato", "SEM INFORMAÇÃO fica de fora", "não carregar as descrições"). A **Ficha da lista de notificações** aparece com o que ainda falta.
4. Clique em **Conferir e carregar**. A janela "Carregar lista de notificações" mostra cada unidade, o que já está no sistema nesses meses e o que falta decidir. Dá para mudar qualquer escolha ali.
5. Clique em **Carregar N notificações**. Só esse botão grava.

O que a carga faz: nas unidades e meses da lista, grava o **total de notificações**, a **auto-notificação** (quando o setor notificador é o mesmo setor notificado, como no sistema antigo), a **classificação**, a **categoria profissional** e, se você quiser, a **descrição**. O que já estava nesses meses é substituído, e mês sem nenhuma linha da unidade fica com zero notificações. Linhas sem setor notificado não entram. Carregar o mesmo arquivo de novo atualiza, não duplica.

Com o ano anterior carregado, a taxa de crescimento do Dashboard passa a ser calculada pelas notificações dos mesmos meses.

## Como carregar a lista do ano direto pela tela Carregar planilha
Tela: /spreadsheet-import
Além do assistente, a tela **Carregar planilha** tem duas abas no alto: **Planilha do mês** e **Lista do ano**. Em **Lista do ano**, escolha o arquivo e clique em **Ler a lista**: abre a mesma janela "Carregar lista de notificações" do assistente, com a conferência de unidades, categorias e classificações. O endereço `Carregar planilha?carregar=lista` abre já nessa aba. Se o arquivo escolhido não for uma lista (é a planilha do mês), a tela diz isso e oferece o botão **Ir para Planilha do mês**.

## Como ver as cargas feitas e desfazer uma carga de planilha ou de lista
Tela: /spreadsheet-import
Depois de gravar, o resultado traz **Desfazer esta carga**. Para ver as cargas antigas, use **Cargas feitas e desfazer** no alto da tela Carregar planilha: lista cada carga (planilha do mês ou lista do ano), quem fez, quando e quantos lançamentos criou ou trocou.

Ao escolher desfazer, o sistema primeiro **mostra o que vai acontecer**, sem mexer em nada: o que a carga criou é apagado, o que ela trocou volta ao número de antes e, na lista do ano, as linhas que ela apagou (inclusive as lançadas à mão) são recolocadas. **O que alguém mudou depois da carga não é tocado**: fica como está e aparece como "ficou como estava", assim como lançamentos de período fechado. Só depois de confirmar o desfazer acontece, tudo ou nada. Cada carga só pode ser desfeita uma vez. A Auditoria registra o desfazer só com a quantidade de lançamentos. Precisa da permissão de importar planilha.
