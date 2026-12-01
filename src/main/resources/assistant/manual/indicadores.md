# Indicadores
Tela: /indicators

## Para que serve a tela Indicadores
A tela **Indicadores** (menu Dashboard → Indicadores) é onde se lançam ou corrigem, por setor e por mês, os percentuais que alimentam o Dashboard e a Série Histórica. Ela tem três abas:
- **Conformidade**: as 8 metas (pulseira, comunicação, medicação, higiene e avaliações de risco de queda e de LP);
- **Queda**: avaliação na admissão e níveis de risco de queda;
- **LP**: avaliação na admissão e níveis de risco de lesão por pressão.

Todos os valores são percentuais de 0 a 100. Esses números também podem entrar pela tela Carregar planilha ou pelo envio do monitoramento.

## Como lançar os indicadores de um mês
Na tela Indicadores (menu Dashboard → Indicadores):
1. Escolha a aba (Conformidade, Queda ou LP).
2. Escolha **Setor**, **Ano** e **Mês**. O Mês só lista os meses que têm período criado e ativo para o setor.
3. Digite os percentuais nos campos. O contador mostra "X de Y indicadores lançados".
4. Clique em **Salvar indicadores**. Aparece "Indicador salvo.".

Dica de teclado: Enter passa para o próximo campo. No botão de salvar, o primeiro Enter mostra "Confirmar?" e o segundo salva.

Para desfazer o que digitou antes de salvar, clique em **Descartar alterações**.

Se aparecer "Selecione setor e ano para continuar." ou "Selecione o período nos filtros acima.", falta escolher algum filtro. Se o mês não aparece na lista, crie o período em Cadastros Gerais → Períodos.

## Quais campos tem a aba Conformidade
Na tela Indicadores (menu Dashboard → Indicadores), aba **Conformidade**, os campos são:
- Pulseira Completa (%)
- Comunicação com o Paciente (%)
- Medicação Identificada Corretamente (%)
- Adesão à Higiene das Mãos (%)
- Avaliação de Risco de Queda na Admissão (%)
- Avaliação de Risco de LP na Admissão (%)
- Avaliação de Risco de Queda Diária (%)
- Avaliação de Risco de LP Diária (%)

Os dois campos "na Admissão" podem ficar vazios. No Dashboard, os cartões de admissão usam primeiro o "Avaliado na Admissão" das abas Queda e LP; o campo da aba Conformidade só é usado quando aquele não existe no mês.

## Quais campos têm as abas Queda e LP
Na tela Indicadores (menu Dashboard → Indicadores):

Aba **Queda**: Avaliado na Admissão (%), Alto Risco (%), Médio Risco (%) e Baixo Risco (%).

Aba **LP**: Avaliado na Admissão (%), Muito Alto (%), Alto Risco (%), Médio Risco (%), Baixo Risco (%), Moderado Risco (%) e Sem Risco (%). **Sem risco** são os pacientes avaliados que não apresentaram risco; quem não foi avaliado não entra nesse campo.

No Dashboard, o último campo da aba LP aparece com o nome **SEM RISCO** nas barras "Risco de LP no período". Os níveis de risco são mostrados no Dashboard como média dos meses com dado.

## Os níveis de risco precisam somar 100%
Sim. Os níveis de risco dividem os pacientes **avaliados**, então na aba **Queda** Alto + Médio + Baixo deve dar **100%**, e na aba **LP** Muito alto + Alto + Moderado + Médio + Baixo + Sem risco também. "Avaliados na Admissão" fica fora dessa soma. Aceita-se 1 ponto de diferença por causa do arredondamento (por exemplo 33,3 + 33,3 + 33,3).

O sistema **não corrige sozinho e não impede de salvar**: ele não tem como saber qual número está errado. Quando a soma não dá 100%, a tela mostra um aviso amarelo embaixo dos campos, e quem corrige é a equipe. Lançamento com tudo zerado (níveis e avaliados) conta como não preenchido e não aparece. Já um lançamento com Avaliados preenchido e os níveis em branco aparece com soma 0%, porque faltou lançar os níveis.

No alto das abas Queda e LP aparece a faixa "lançamentos em que a soma dos riscos não dá 100% — conferir". Ao abrir, ela lista unidade, mês e a soma; clicando num item, a tela abre aquele mês para corrigir. Pelo monitoramento (planilha do tablet) a soma sempre fecha, porque o sistema conta os pacientes de cada nível. O assistente também pode listar esses lançamentos.

## Quais valores os campos de indicador aceitam
Na tela Indicadores (menu Dashboard → Indicadores), cada campo aceita um número de **0 a 100**, com até **duas casas decimais**, usando ponto como separador (por exemplo 87.5). O campo simplesmente não aceita o que for digitado fora disso (por exemplo 101, número negativo ou vírgula).

Se você apagar um campo que já tinha valor salvo, o valor anterior é mantido. Para zerar, digite 0. Campo que nunca foi preenchido fica vazio e não conta como zero no Dashboard.

## Por que não consigo editar os indicadores de um mês
Na tela Indicadores (menu Dashboard → Indicadores), os campos ficam bloqueados quando:
- o período está **fechado**: aparece "🔒 Este período está fechado. Reabra em Cadastros Gerais › Períodos para editar.";
- o seu cargo não tem a permissão de criar ou editar aquele indicador (os botões Salvar e Descartar não aparecem). A permissão é dada na tela Usuários → Permissão por Cargo.

Se o salvamento falhar, a mensagem de erro aparece acima dos campos. Se a tela mostrar "Erro ao carregar indicador de conformidade." (ou de risco de queda, ou de LP), clique em tentar de novo.

## Como exportar a planilha do mês pela tela Indicadores
Na tela Indicadores (menu Dashboard → Indicadores), o botão **Exportar planilha do mês** ("Baixar todos os lançamentos de um mês em uma planilha") abre uma janela com o campo **Mês**. Escolha o mês e clique em **Baixar planilha**. O arquivo traz tudo o que foi lançado no mês: notificações e indicadores de todas as unidades. Aparece "Planilha do mês baixada".

Os meses oferecidos são os do ano escolhido no filtro; no ano atual, só até o mês corrente. O botão só aparece para quem tem a permissão de ver relatórios. O mesmo botão existe na tela Notificações.

## O que significa quando um valor que digitei não é aceito na tela Indicadores
Se você digita algo que o campo não aceita (maior que 100, mais de 2 casas depois da vírgula), o campo mantém o valor anterior e mostra "Use um valor de 0 a 100, com até 2 casas depois da vírgula". Se o **sistema** recusa o valor ao salvar, o motivo aparece embaixo do campo ("O sistema recusou este valor: ..."), o que você digitou **continua lá** e nada é descartado: corrija e salve de novo.

A tela também abre já filtrada quando vem de outro lugar (Raio-X ou resultado de uma carga): o endereço `Indicadores?setor=...&mes=AAAA-MM` seleciona o setor e o mês. Se o setor ou o período não existe, a tela avisa em vez de abrir outro lugar.
