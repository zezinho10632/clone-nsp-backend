# Dashboard Gestão à Vista
Tela: /dashboard

## Para que serve o Dashboard Gestão à Vista
O **Dashboard** (menu Dashboard → Dashboard) é o painel "GESTÃO À VISTA DE INDICADORES DE SEGURANÇA DO PACIENTE". Ele mostra, para um setor (ou para o hospital, em "Geral") e um intervalo de meses, as notificações recebidas, as auto-notificações, as classificações e descrições das notificações, as categorias profissionais que notificam, os eventos adversos, a conformidade das metas e o risco de queda e de lesão por pressão (LP).

O painel é dividido em três páginas, escolhidas nos botões do topo: **1 Visão geral**, **2 Categorias e identificação** e **3 Risco e higiene**. Os números vêm do que foi lançado nas telas Indicadores e Notificações, da planilha mensal (Carregar planilha) e do envio do monitoramento.

Quem abre: quem tem a tela "Dashboard e Relatório IA" liberada em Acessos. O Administrador abre sempre.

## Como usar os filtros do Dashboard
No Dashboard (menu Dashboard → Dashboard), a barra de filtros tem:
- **Setor**: "Geral" (o hospital todo) ou um setor;
- **Ano**: os anos que têm períodos cadastrados;
- **De** e **Até**: o mês inicial e o final do intervalo.

Ao abrir, o ano vem no ano atual (se houver períodos nele; senão, no ano mais recente) e o intervalo vai de janeiro até o mês anterior ao atual. Se você escolher "De" depois de "Até", o outro campo se ajusta sozinho.

O botão **Recarregar** busca os números de novo. Se aparecer "Sem anos disponíveis para visualizar o dashboard", não há períodos cadastrados; crie-os em Cadastros Gerais → Períodos.

O título do painel mostra o setor escolhido e o período, por exemplo "JANEIRO A SETEMBRO 2026".

## Como passar as páginas do Dashboard
No Dashboard (menu Dashboard → Dashboard) há três páginas:
1. **Visão geral**: os 8 cartões das metas, notificações recebidas, auto-notificações, classificação e descrição das notificações.
2. **Categorias e identificação**: ranking de categorias profissionais, comparativo de eventos adversos, conformidade da meta de identificação e de medicamentos identificados.
3. **Risco e higiene**: risco de queda e de LP na admissão e conformidade de higiene das mãos.

Para trocar de página: clique nos botões numerados do topo, use as setas "Página anterior" e "Próxima página" no rodapé, as setas do teclado (esquerda e direita) ou arraste o dedo para o lado no tablet. Depois da página 3, a próxima volta para a 1.

## O que são os 8 cartões coloridos do Dashboard
Na página 1 do Dashboard (menu Dashboard → Dashboard) aparecem 8 cartões:
PULSEIRA COMPLETA; COMUNICAÇÃO COM O PACIENTE; MEDICAÇÃO IDENTIFICADA CORRETAMENTE; ADESÃO À HIGIENE DAS MÃOS; AVALIAÇÃO DE RISCO DE QUEDA NA ADMISSÃO; AVALIAÇÃO DE RISCO DE QUEDA DIÁRIA; AVALIAÇÃO DE RISCO DE LP NA ADMISSÃO; AVALIAÇÃO DE RISCO DE LP DIÁRIA.

Cada cartão mostra a **média simples dos meses com dado** dentro do intervalo escolhido. Meses sem lançamento não entram na média; se nenhum mês tem dado, aparece um travessão.

Os dois cartões "na admissão" usam o percentual "Avaliado na Admissão" lançado nas abas Queda e LP da tela Indicadores. Só quando esse valor não existe no mês é usado o campo de admissão da aba Conformidade.

## Como é calculada a taxa de crescimento das notificações
No painel "Número de notificações recebidas" (página 1 do Dashboard), ao lado do total aparece a taxa de crescimento em % com uma seta. A legenda diz: "taxa de crescimento comparada ao ano anterior".

Regra usada (desde 26/10/2026, a pedido do NQSP):
- Se o ano anterior tem notificações lançadas, o painel **calcula**: soma as notificações dos meses do intervalo que têm dado nos dois anos e compara com os mesmos meses do ano anterior. Taxa = (total deste ano − total do ano anterior) ÷ total do ano anterior × 100, arredondado sem casas. Exemplo: UTI Geral 1, jan–set/2026 = 257 e jan–set/2025 = 204, taxa = 26%.
- Só quando o ano anterior não tem notificações é que vale a **taxa de crescimento digitada** para o setor e o ano (menu Dashboard → Notificações, aba Total, botão "Definir taxa de crescimento").

As notificações de jan–set/2025 foram carregadas em 26/10/2026 da planilha "NOTIFICAÇÃO 2025" do NQSP (uma linha por notificação). As unidades 2A e 2B de 2025 ainda não entraram, porque a planilha não diz a qual das duas unidades 2A (Gastro ou Oncohemato) e 2B (Cardio ou Neuroclínica) do sistema cada notificação pertence.

Taxa negativa aparece em vermelho, com a seta para baixo. O Modo automático usa a mesma regra. Se o ano anterior não tem dados nos mesmos meses e não há taxa digitada, a taxa não aparece.

## Como é calculado o percentual de auto-notificações
Na página 1 do Dashboard, o painel "Número de auto-notificações efetuadas" mostra o total de auto-notificações do intervalo e um gráfico de rosca com Notificações e Auto-notificações. O percentual no centro da rosca é:

**auto-notificações do período ÷ notificações recebidas no período × 100**, arredondado sem casas.

Exemplo: 70 auto-notificações em 257 notificações dão 27%. O cálculo usa os totais do período, e não a média dos percentuais de cada mês.

## O que mostram Classificação e Descrição das notificações
Na página 1 do Dashboard (menu Dashboard → Dashboard):
- **Classificação das notificações recebidas**: barras com a soma de cada classificação no intervalo, da maior para a menor (até 20 classificações com quantidade).
- **Descrição das notificações mais recorrentes recebidas**: barras com cada descrição, com o "Total" no topo. Se houver mais de 36 descrições, as menores são somadas numa linha "DEMAIS DESCRIÇÕES".

Grafias diferentes do mesmo nome viram uma barra só, nas descrições, nas classificações e no ranking de categorias profissionais: acento, maiúscula, plural ("FALHA" = "FALHAS", "EXAMES" = "EXAME", "PROFISSIONAIS" = "PROFISSIONAL") e os erros de digitação apontados pelo NQSP ("INFRASESTRUTURA", "PROFFISIONAL"). PAV e PAVM também viram uma barra só, por serem o mesmo evento. O nome mostrado é a grafia correta (no singular e com acento), e não a mais usada: "FALHA NO EXAME DE IMAGEM", e não "FALHAS NO EXAMES DE IMAGEM". Para corrigir a grafia nos lançamentos, use o Raio-X (botão Unificar).

Nos 8 cartões do topo, quando algum mês do intervalo não tem dado, o cartão mostra no canto "sem SET" (por exemplo): a média usa só os meses com dado. Isso acontece com a higiene das mãos nas UTIs em setembro/2026, que é monitorada pelo SCIRAS.

Se em algum mês a soma das descrições não bate com o total de notificações do mês, aparece um aviso como "As descrições somam X a mais (ou a menos) que o total de notificações em …", com o link **Ver no Raio-X**, que explica a diferença por unidade.

## O que mostra a página Categorias e identificação
Na página 2 do Dashboard (menu Dashboard → Dashboard):
- **Ranking de categorias profissionais notificantes**: as 8 categorias que mais notificaram no intervalo; as demais são somadas em "Demais". Fica do maior para o menor.
- **Comparativo de nº de casos de eventos adversos gerenciados x nº de notificações**: por mês. A legenda explica que os eventos adversos são os registrados pela enfermagem na planilha de indicadores de qualidade: LP, perda de CVC, sonda, PCR, queda, extubação acidental.
- **Conformidade da meta de identificação** e **Conformidade de medicamentos identificados corretamente**: gráficos por mês com a linha da meta do mês final do período (hoje 90%; o administrador muda em Metas do Dashboard).

## O que mostra a página Risco e higiene
Na página 3 do Dashboard (menu Dashboard → Dashboard):
- **Avaliação de risco de queda na admissão**: o percentual avaliado por mês e as barras "Risco de queda no período" com ALTO, MÉDIO e BAIXO.
- **Avaliação de risco de LP na admissão**: o percentual avaliado por mês e as barras "Risco de LP no período" com MUITO ALTO, ALTO, MODERADO, MÉDIO, BAIXO e SEM RISCO.
- **Conformidade de higiene de mãos**: por mês, com a linha da meta do mês final do período (hoje 90%; o administrador muda em Metas do Dashboard).

As barras de nível de risco mostram a média simples dos meses com dado. Na higiene das mãos aparece também uma seta que compara os dois últimos meses com dado: verde quando subiu, vermelha quando caiu, e "estável" quando não mudou (por exemplo "+5% SET vs AGO").

## Para que serve o botão Timer
No Dashboard (menu Dashboard → Dashboard), na página 1, o botão **Timer** liga a atualização automática: com ele ligado, o painel busca os números de novo a cada 60 segundos. Aparece "Atualização automática a cada 60 s ativada". Clique de novo para desligar ("Atualização automática desativada").

O Timer não troca de setor nem de página. Para um painel que passa sozinho pelos setores, use o **Modo automático**.

## Como usar o Modo automático do Dashboard
Tela: /dashboard?kiosk=1
O **Modo automático** (último item do menu Dashboard) mostra a página 1 do painel em tela cheia, sem o menu, e troca de setor sozinho **a cada 15 segundos**: começa em "Geral" e passa por cada setor ativo, voltando ao início. Uma barra no topo mostra o tempo até a próxima troca.

Ele usa o ano mais recente e o intervalo de janeiro até o mês anterior ao atual. É útil para deixar o painel em uma TV.

Para sair, clique na faixa "Modo automático · alterna os setores a cada 15 s · clique ou Esc para sair" ou aperte **Esc**. As setas do rodapé abrem as páginas 2 e 3 no Dashboard normal.

## Como exportar o Dashboard em PDF
No Dashboard (menu Dashboard → Dashboard), escolha o setor, o ano e os meses e clique em **Exportar PDF**. O sistema gera um arquivo com **uma página para cada uma das 3 páginas do painel**, sempre no tamanho de tela de computador, qualquer que seja a sua janela. O nome do arquivo começa com "gestao-a-vista-", seguido do setor e do período.

A geração leva alguns segundos, porque o sistema passa pelas três páginas para desenhar os gráficos. Espere terminar antes de clicar em outra coisa. Se der erro, aparece "Não foi possível gerar o PDF. Tente novamente.".

O botão fica desabilitado enquanto o painel não carregou.

## Como baixar o Dashboard em PowerPoint
No Dashboard (menu Dashboard → Dashboard), clique em **PowerPoint** ("Baixar como PowerPoint editável"). O sistema gera um arquivo .pptx com os mesmos dados do painel, usando gráficos do próprio PowerPoint, que podem ser editados depois. O nome do arquivo começa com "gestao-a-vista-", seguido do setor e do período.

Se der erro, aparece "Não foi possível gerar o PowerPoint. Tente novamente.". O botão fica desabilitado enquanto o painel não carregou ou enquanto outra exportação está em andamento.

## Como ver de onde vem um número do Dashboard
O Dashboard não tem esse botão: o quadro, o PDF e o PowerPoint ficam iguais ao protótipo. Para saber de onde veio o número de uma unidade, abra a **Série histórica** (menu Dashboard → Série histórica), escolha a unidade no filtro Setor e toque em **De onde vêm estes números**. Abre o painel "De onde vem este número", que diz, mês a mês, como o indicador da unidade chegou ao sistema: aprovado no Monitoramento (por quem e quando), planilha mensal carregada (por quem e quando) ou lançado em Indicadores (por quem e quando). Se nada ficou gravado, o painel diz **"Origem não registrada"**; o sistema não adivinha. Cada mês tem o link **Corrigir em Indicadores**, que abre Indicadores já na unidade e no mês. Com o filtro Setor em **Geral** o número junta todas as unidades e o painel pede para escolher uma unidade. Nas abas de notificações o painel explica que esses números vêm da planilha mensal.
