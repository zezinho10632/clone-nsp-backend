# Raio-X dos indicadores
Tela: /raio-x

## Para que serve o Raio-X dos indicadores
O **Raio-X dos indicadores** (menu Dashboard → Raio-X) analisa todos os indicadores já lançados num período e entrega um diagnóstico gerencial, com evidência de cada ponto. Ele procura problemas em três dimensões:
- **Consistência**: os dados estão completos, coerentes e bem preenchidos?
- **Desempenho**: como os resultados estão em relação às metas e ao tempo?
- **Problemas**: o que só aparece cruzando as informações?

Cada problema encontrado é um **achado**, que pode ser tratado e acompanhado. O Raio-X também escreve uma "Leitura para a gestão". Quem abre: quem tem a tela Raio-X liberada em Acessos.

## Como rodar o Raio-X
No menu Dashboard → Raio-X, escolha:
- **Unidade**: "Todas as unidades" ou uma unidade ativa;
- **Ano**, **De** e **Até**: o período analisado.

Clique em **Rodar Raio-X** (na primeira vez, **Rodar o primeiro Raio-X**). Enquanto analisa, a tela mostra "Analisando todos os indicadores lançados…", conferindo campos e fórmulas, comparando com as metas e cruzando as informações das unidades.

Cada análise vira uma **execução** numerada ("EXECUÇÃO Nº"), guardada. Para abrir uma anterior, use o campo **Execuções guardadas** ou a aba **Execuções**. Se aparecer "Sem períodos disponíveis", cadastre os períodos antes.

## O que significam os números do topo do Raio-X
Numa execução do Raio-X (menu Dashboard → Raio-X), o cabeçalho mostra quantas unidades foram analisadas, os meses com dado, os meses "ainda sem carga completa" e quem rodou. Abaixo, quatro números:
- **Campos preenchidos** (antes "Completude dos dados"): quanto dos campos esperados está preenchido;
- **Total de notificações confere** (antes "Notificações conciliadas"): em quantos meses o total de notificações é igual às bases detalhadas;
- **Indicadores na meta**: quantos indicadores estão na meta no último mês de cada unidade ("X de Y");
- **Achados críticos**: quantos achados pedem ação imediata.

Se houver execução anterior, aparece a comparação: quantos achados são **novos**, quantos **saíram** e quantos foram **reabertos**.

## Como ler os achados do Raio-X
No Raio-X (menu Dashboard → Raio-X), a aba **Visão geral** mostra um cartão por dimensão (Consistência, Desempenho, Problemas) com o número de achados por gravidade, o "Acompanhamento prioritário" e a "Leitura para a gestão". Clique em **Ver os achados** ou nas abas da dimensão para a lista.

Cada achado mostra a **gravidade** (Crítico, Alto, Médio, Baixo, ou Destaque para pontos positivos), onde aconteceu (unidade, indicador, período), a **situação** e selos como Novo, Reaberto ou "Recorrente desde".

Filtros da lista: **Buscar** (unidade, indicador ou texto), **Unidade**, **Gravidade** e **Situação** (começa em "A tratar (aberto e em análise)"). Marque "Mostrar destaques positivos" para ver os destaques.

## Como tratar um achado do Raio-X
No Raio-X (menu Dashboard → Raio-X), clique em **Tratar** (ou **Atualizar**) no achado. Na janela "Tratar achado":
1. Escolha a situação: **Aberto**, **Em análise**, **Resolvido** ou **Justificado**.
2. Escreva o que foi feito ou verificado (de 5 a 1000 caracteres), ou use uma **Resposta pronta**: "Corrigido no lançamento", "Corrigido na planilha", "Conferido, está correto" ou "Não se aplica".
3. Salve.

A janela mostra o **Histórico deste achado**: em quantas execuções ele apareceu e cada tratamento, com quem, quando e a anotação. Se faltar texto: "Escreva o que foi feito ou verificado (mínimo de 5 caracteres)".

Um achado tratado pode voltar como **Reaberto** se o problema aparecer de novo numa nova execução.

## Como unificar descrições escritas de jeitos diferentes
Quando o Raio-X encontra a mesma descrição de notificação escrita de formas diferentes, a janela **Tratar achado** mostra "Resolver de uma vez: qual grafia fica?", com cada grafia e quantas vezes aparece no período.

Escolha a grafia correta e clique em **Unificar**. O sistema troca todos os lançamentos, de todos os meses e unidades, para a grafia escolhida e marca o achado como resolvido. Use com cuidado, porque a troca vale para todo o histórico.

## O que é o Panorama das unidades e o Acompanhamento prioritário
No Raio-X (menu Dashboard → Raio-X):
- **Panorama das unidades** (aba Desempenho): tabela com o último mês com dado de cada indicador de conformidade, por unidade, e a meta de cada coluna. As cores indicam **na meta**, **até 10 pts abaixo** e **mais de 10 pts abaixo**. Uma seta ▲ ou ▼ aparece quando a variação contra o mês anterior é de 5 pontos ou mais. A coluna "Fora" conta os indicadores fora da meta.
- **Acompanhamento prioritário** (Visão geral): unidade e indicador que mais pedem ação, considerando distância da meta, queda recente, reincidência e comparação. Mostra o valor, a meta e o mês.

## Como gerar a leitura da IA e baixar o relatório do Raio-X
No Raio-X (menu Dashboard → Raio-X), a aba **Leitura da IA** traz a "Leitura para a gestão": um Resumo, e para cada tema "O que os dados mostram", "Hipóteses a investigar" e "O que falta para concluir", além das Prioridades.

- **Escrever com IA** (ou **Escrever de novo com IA**) pede o texto à IA.
- **Leitura automática (regras)** gera o texto pelas regras do sistema, sem IA.

A tela mostra quem gerou e quando, e se foi "IA" ou "Automática (regras)". Hipóteses não são conclusões: servem para orientar a conversa com as equipes; os números vêm sempre dos achados.

O botão **Baixar relatório**, no topo da execução, baixa o relatório da execução em PDF. A aba **Histórico** lista execuções, tratamentos, reaberturas, leituras e relatórios, com filtro **Tipo**.

## Como corrigir um achado do Raio-X
Na aba **Consistência**, os achados aparecem **agrupados por causa** (por exemplo "Níveis de risco que não somam 100%"), com a quantidade de cada tipo. Cada achado de lançamento tem o botão **Corrigir em Indicadores (unidade · mês)** ou **Corrigir em Notificações (unidade · mês)**, que abre a tela já na unidade e no mês do achado (endereço `?setor=...&mes=AAAA-MM`). Corrija, volte ao Raio-X e rode de novo para o achado sair. O botão não aparece para destaques positivos nem para achados já resolvidos.
