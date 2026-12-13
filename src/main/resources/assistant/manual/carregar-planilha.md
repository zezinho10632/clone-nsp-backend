# Carregar planilha mensal do Dashboard
Tela: /spreadsheet-import

## Para que serve a tela Carregar planilha
A tela **Carregar planilha** (menu Dashboard → Carregar planilha) importa a **planilha mensal** com Notificações, Metas, Risco de Queda, Risco de LPP e Eventos Adversos de todas as unidades, tudo num único arquivo .xlsx. Os dados entram nas telas Notificações e Indicadores e aparecem no Dashboard e na Série Histórica.

Cada aba é opcional: dá para mandar só **NOTIFICAÇÕES** e **EVENTOS ADVERSOS** (metas e riscos agora vêm do monitoramento). Aba que não existe, ou que ficou só com os títulos e sem números, é deixada de lado sem erro; só é recusado o arquivo sem dado em nenhuma das cinco abas ("A planilha não tem dados em nenhuma das abas NOTIFICAÇÕES, METAS, RISCO QUEDA, RISCO LP ou EVENTOS ADVERSOS."). Aba que entra na carga continua sendo conferida: número errado (por exemplo "METAS, linha 5, coluna C: o valor "abc" não é um número") ou a aba NOTIFICAÇÕES sem a coluna SETOR NOTIFICADOR impedem a carga. Se o problema está numa aba que você não precisa (por exemplo METAS com números velhos ou errados na planilha antiga), dá para carregar **sem essa aba**: ela fica de fora e não atrapalha as outras. Só as abas que entram na carga são gravadas; as outras não mudam nada no site.

A importação tem quatro passos: **Upload**, **Revisão**, **Conferência** e **Resultado**. Nada é gravado antes da conferência final.

Esta tela é diferente do botão "Carregar planilha" da Distribuição do monitoramento, que carrega a planilha preenchida no tablet.

## Como carregar a planilha mensal passo a passo
No menu Dashboard → Carregar planilha:
1. **Upload**: escolha o **Mês de referência**, confira o **Ano** e arraste o arquivo .xlsx para a área indicada ou clique em "Clique para selecionar". Clique em **Continuar**. A tela mostra "Analisando a planilha…".
2. **Revisão**: confira o que vai mudar e resolva as pendências (setores, classificações, categorias e períodos). Clique em **Avançar para conferência**.
3. **Conferência**: confira os totais e clique em **Confirmar e Enviar**.
4. **Resultado**: veja quantos lançamentos foram enviados. Clique em **Ver em Notificações** ou em **Carregar outro arquivo**. Se algo ficou de fora, cada item vem com a causa em uma frase e um botão **Corrigir** que abre a tela certa (Cadastros com o nome buscado, Indicadores ou Notificações do setor e do mês, Períodos).

Se sair da tela no meio, o sistema pergunta "Sair agora descarta a planilha carregada. Deseja sair?".

## Quais arquivos a tela Carregar planilha aceita
Na tela Carregar planilha (menu Dashboard → Carregar planilha), o arquivo precisa ser **.xlsx** e ter no máximo **10 MB**. Mensagens:
- "Selecione um arquivo .xlsx.": o arquivo tem outro formato (por exemplo .xls, .csv ou PDF). Abra no Excel e salve como .xlsx.
- "O arquivo está vazio.".
- "O arquivo passa de 10 MB.".
- "Informe um ano entre 2000 e 2100.".

Se a análise falhar, a tela mostra **"Não consegui ler a planilha."**, o motivo (com a aba, a linha e a coluna, por exemplo "METAS, linha 5, coluna C: o valor "abc" não é um número") e o que fazer: confirmar o título da coluna, a aba, corrigir a célula no Excel, abrir o período em Cadastros, ou, quando o arquivo é a lista do ano, usar a opção **Lista do ano** (botão no próprio aviso). O botão Continuar fica desabilitado até um arquivo válido ser escolhido.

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
- **Total de notificações**, **Casos de eventos adversos** e **Notificações de eventos adversos**;
- **Média das metas no mês**, meta por meta, e a média geral.

Antes do botão, a conferência **avisa sem bloquear** quando: os níveis de risco de queda ou de LPP de uma unidade não somam 100% (com 1 ponto de folga); o total de notificações não bate com a soma das descrições; ou o mês que a planilha parece ter é diferente do mês escolhido. Você decide se grava assim mesmo. Se o botão está cinza, o motivo aparece logo abaixo dele.

A gravação é feita de uma vez: ou todos os blocos entram, ou nenhum. Registros já existentes neste mês são atualizados.

Se ainda há itens não mapeados, marque a caixa que diz que você pode continuar e enviar apenas o que foi resolvido, ou volte em **Voltar à revisão**. Depois clique em **Confirmar e Enviar**.

## O que acontece quando a importação dá erro ou termina
Na tela Carregar planilha, se o envio falhar, aparece a mensagem de erro seguida de "**Nada foi gravado.**": nenhum dado do arquivo entrou, então é seguro corrigir e enviar de novo.

Quando dá certo, o passo **Resultado** mostra "Carga feita" (ou "Carga feita, com itens que ficaram de fora"), o total de "lançamentos enviados" e de "pendência(s)", e cada bloco (Notificações, Metas, Risco de Queda, Risco de LPP, Eventos Adversos) com quantos foram enviados e quantos ficaram pendentes.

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
