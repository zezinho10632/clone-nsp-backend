# Painel do monitoramento
Tela: /monitoring/panel

## Para que serve o Painel do monitoramento
O **Painel do monitoramento** (menu Monitoramento → Painel do monitoramento) é a visão do gestor e do administrador sobre o monitoramento das metas no mês. Ele tem quatro abas: **Visão geral**, **Por meta**, **Pacientes** e **Correções**.

No topo ficam os filtros **Competência** (o mês) e **Unidade** ("Todas as unidades do mês"), e os botões **Atualizar**, **Exportar planilha do mês** e, para o administrador, **Distribuição do mês**.

Se aparecer "Nenhuma unidade distribuída em [mês].", o administrador ainda não distribuiu as unidades daquele mês.

## Faixa do mês no topo do monitoramento
Tela: /monitoring/panel
No topo do Painel, da Distribuição e do Aprovar aparece a **faixa do mês**, por exemplo "Novembro 2026: 5 unidades · 3 lançando · 1 para aprovar · 1 aprovada". Ela usa os dados que a tela já carregou e mostra só o que a pessoa pode abrir: cada parte é um link (todas as unidades vão à Distribuição; "lançando", "para aprovar" e "aprovada" vão ao Aprovar já filtrado; quem não tem acesso ao Aprovar vê os links levando ao Painel). Quando todas as unidades estão aprovadas, a faixa diz "Mês completo". Os números não mudam por causa da faixa: ela só conta.

## O que mostra a aba Visão geral do Painel do monitoramento
No Painel do monitoramento (menu Monitoramento → Painel do monitoramento), aba **Visão geral**:
- **Unidades no mês**: tabela com Unidade, Monitoramento de (colaborador responsável), Lançados (barra), Situação (Em andamento, Enviado com X de Y · aguardando aprovação, Aprovado ou Competência fechada), Alter. (número de alterações) e o percentual de cada meta, de M01 a M07, com cor. Clique na linha para abrir a unidade.
- **O que entra na Conformidade e na Série Histórica**: os 8 valores calculados com o que foi lançado. Eles só vão para os indicadores quando a unidade é aprovada em **Aprovar monitoramento**. Com uma unidade escolhida aparece o link **Ver no Dashboard**, que abre o Dashboard já nessa unidade, no ano e no mês da competência.
- **Últimas correções**: as 4 mais recentes (quem corrigiu, em qual paciente e por quê), com **Ver todas (N)**.

## O que mostra a aba Por meta do Painel
No Painel do monitoramento (menu Monitoramento → Painel do monitoramento), aba **Por meta**, há um cartão para cada meta:
- Metas 01, 02, 03, 06 e 07: o percentual da meta e uma tabela por pergunta com Sim, Não, N/A, Válidos e %. Perguntas que não entram no percentual aparecem como "Só informação". O cartão diz quantos pacientes entraram e que "NÃO SE APLICA fica fora da conta".
- Metas 06 e 07: também a "Avaliação na admissão · meta de qualidade 95%" e a distribuição dos níveis de risco.
- Meta 05: a adesão total, por categoria profissional e por momento ("X de Y"), a Técnica correta e quantas observações estavam com adorno.

Use o filtro Unidade para ver uma unidade só ou todas juntas.

## Como usar a aba Pacientes do Painel e lançar pelo computador
No Painel do monitoramento (menu Monitoramento → Painel do monitoramento), aba **Pacientes** ("Pacientes do mês"):
- Escolha **Pacientes · metas 01, 02, 03, 06, 07** ou **Higiene das mãos · meta 05**.
- Filtros: **Pessoa** (quem lançou, o responsável ou quem alterou), **Nome, registro ou leito** (sem diferenciar acento) e **Só com alterações**.
- Colunas: Paciente · unidade, Admissão, Monitoramento, Monitoramento de · lançamento, Última alteração, Metas e Alterações. Clique na linha para abrir a ficha.

Para lançar pelo computador, clique em **Lançar paciente** (ou **Lançar observação**). Se houver uma unidade escolhida (ou só uma no mês), a ficha abre direto; senão abre "Escolha a unidade" para escolher e clicar em **Abrir ficha**.

## Como ver as correções feitas no monitoramento
No Painel do monitoramento (menu Monitoramento → Painel do monitoramento), aba **Correções**, aparece cada alteração em lançamentos do mês: Quem, Quando, Paciente · unidade, Pergunta, Antes, Depois e Justificativa. A aba mostra o total no título.

Filtros: **Quem corrigiu**, **Quando** ("Antes e depois do envio", "Antes do envio" ou "Após o envio") e **Buscar correções**. Clique numa correção para abrir a ficha do lançamento. Se nada aparece: "Nenhuma correção encontrada.".

As correções feitas ao carregar de novo a planilha do tablet aparecem com a justificativa "Planilha [arquivo] carregada de novo".

## Como exportar a planilha do mês do monitoramento
No Painel do monitoramento (menu Monitoramento → Painel do monitoramento), escolha a Competência e clique em **Exportar planilha do mês** ("Baixar o monitoramento de todas as unidades e metas do mês em uma planilha"). Aparece "Planilha do mês baixada".

Se alguma unidade ainda não enviou, abre a pergunta "Exportar a planilha do mês?", dizendo quantas unidades ainda não enviaram; elas entram na planilha marcadas como em andamento ou não iniciadas. Clique em **Exportar mesmo assim** para baixar.

O botão fica desabilitado enquanto o painel não carregou. Este botão fica no Painel; a tela Distribuição não tem botão de exportar.
