# Monitoramento das metas: lançamento
Tela: /monitoring

## Para que serve o Monitoramento das metas
O sistema **Monitoramento** substitui a planilha do tablet usada para monitorar as metas de segurança nas unidades. O fluxo é:
1. O administrador **distribui** as unidades do mês para os colaboradores (Monitoramento → Distribuição).
2. O colaborador (no tablet) e o gestor (no computador) **lançam** pacientes e observações de higiene das mãos.
3. O sistema **calcula** os percentuais de cada meta.
4. O colaborador **envia** a unidade, que fica **aguardando aprovação**.
5. O administrador confere em **Aprovar monitoramento** e clica em **Aprovar**. Só então o resultado do mês entra nos indicadores (Conformidade, Risco de queda e Risco de LP), que aparecem no Dashboard e na Série Histórica.

As metas são: Meta 01 Identificação do paciente, Meta 02 Comunicação efetiva, Meta 03 Segurança na medicação, Meta 05 Higiene das mãos, Meta 06 Prevenção de queda e Meta 07 Prevenção de lesão por pressão. As metas 01, 02, 03, 06 e 07 são feitas com o mesmo paciente; a Meta 05 observa o profissional.

## Como usar a tela Meu monitoramento
Tela: /monitoring
A tela **Meu monitoramento** (menu Monitoramento → Meu monitoramento) é a tela do colaborador no tablet. Ela mostra "Olá", seu primeiro nome, o seletor de **Competência** (o mês) e a barra de conexão.

Há um cartão para cada unidade atribuída a você no mês, com:
- o nome da unidade e "X de Y lançamentos no mês";
- a situação: **Em andamento**, **Enviado com X de Y** ou **Competência fechada**;
- a barra de progresso total e uma barra para cada meta (Meta 01 a Meta 07);
- "N alterações no histórico", quando houver;
- **Abrir unidade**.

Se aparecer "Nenhuma unidade atribuída em [mês]. O administrador ainda não distribuiu as unidades deste mês.", peça ao administrador para fazer a Distribuição. O administrador não vê "Meu monitoramento" no menu; ele abre as unidades pelo Painel do monitoramento.

## Como trocar o mês (competência) no monitoramento
Nas telas do Monitoramento, o seletor **Competência** mostra o mês atual (por exemplo "Outubro 2026"). Para trocar:
- use as setas **Mês anterior** e **Próximo mês** ao lado do nome do mês; ou
- clique no nome do mês para abrir o calendário, troque o ano nas setas e clique no mês desejado.

A tela recarrega as unidades e os lançamentos do mês escolhido. Cada mês tem a sua própria distribuição e os seus próprios lançamentos.

## O que mostra a tela da unidade no monitoramento
Tela: /monitoring/units/:sectorId
Ao clicar em **Abrir unidade** (em Meu monitoramento) ou numa linha do Painel, abre a tela da unidade. Ela mostra o nome da unidade, a situação, a linha "[mês] · monitoramento de [responsável] · X de Y lançamentos" e o progresso de cada meta.

Há duas abas: **Pacientes (N)** e **Higiene das mãos (N)**. Cada paciente mostra nome, registro, leito, admissão, data do monitoramento, quem lançou e quando, e as fichas das metas: **completa**, **falta responder** ou **não se aplica**. Cada observação mostra turno, data e "Higienizou em X de Y momentos". O selo **No tablet** indica que o lançamento ainda não foi enviado ao sistema.

Marque **Só incompletos** para ver só o que falta completar (paciente salvo já conta em todas as metas que se aplicam; aqui aparecem, por exemplo, observações de higiene incompletas em UTI). Clique num lançamento para abrir a ficha. O botão de voltar leva a "Meu monitoramento" ou ao "Painel do monitoramento", conforme de onde você veio.

## Como lançar um novo paciente no monitoramento
Tela: /monitoring/patient
1. Na tela da unidade, aba **Pacientes**, toque em **Novo paciente** ("Os dados do paciente valem para as metas 01, 02, 03, 06 e 07").
2. Em **Dados do paciente**, preencha **Nome do paciente \*** e **Registro \***. Leito, **Data de admissão na unidade** e **Data do monitoramento** (vem com a data de hoje) são opcionais.
3. Responda as perguntas da Meta 01. Use **Próxima: Meta 02** para seguir, ou toque nas abas das metas.
4. Clique em **Salvar paciente**, ou em **Salvar e novo paciente** para já abrir uma ficha em branco.

Os dados do paciente são digitados uma vez e valem para as cinco metas. Mensagens: "Informe o nome do paciente.", "Informe o registro.", "Informe uma data válida.". Limites: nome até 160 caracteres, registro e leito até 120.

## Como responder as perguntas das metas na ficha do paciente
Na ficha do paciente (Monitoramento → unidade → paciente), cada meta tem uma aba com ícone, número e nome. A aba mostra ✓ quando a meta está completa, traço quando está "não se aplica" e um ponto quando foi começada.

- Toque na resposta (SIM, NÃO, NÃO SE APLICA ou uma opção da lista). **Toque de novo para desmarcar.** Depois da resposta, a ficha passa para a próxima pergunta.
- Perguntas marcadas "Opcional" podem ficar em branco.
- Algumas perguntas só aparecem conforme outra resposta. Exemplo: na Meta 03, o grupo "Conferência do rótulo" só aparece quando "Paciente com medicação em infusão?" é SIM.
- Marque **Não se aplica a este paciente** para tirar o paciente só daquela meta. Ele continua contando nas outras metas.

Desde 03/11/2026, **todo paciente salvo conta em todas as metas que se aplicam a ele**, mesmo com perguntas em branco. Só não conta na meta marcada "Não se aplica a este paciente". As respostas em branco não entram no percentual de SIM e NÃO. Enquanto a ficha ainda não foi salva, ela mostra o que falta responder.

## O que significam os avisos ao salvar um paciente
Ao salvar na ficha do paciente (Monitoramento → unidade → paciente):
- "Paciente salvo com todas as metas completas.": o paciente foi gravado e conta em todas as metas que se aplicam a ele.
- Quando o tablet está sem internet, a palavra muda para "guardado no tablet".
- "Nada foi alterado": você clicou em salvar sem mudar nada.
- "Não foi possível salvar. Tente de novo.": erro ao gravar.

Salvar com perguntas em branco é permitido: o paciente salvo conta no progresso de todas as metas que se aplicam. Abra de novo quando puder para completar as respostas, porque só as respostas dadas entram nos percentuais.

## O que fazer quando aparece Paciente já lançado hoje
Na ficha do paciente (Monitoramento → unidade → paciente), ao salvar um paciente novo cujo **registro** já foi lançado **na mesma unidade com a mesma data de monitoramento**, abre a janela **Paciente já lançado hoje**. Ela mostra o nome e o leito do lançamento existente.

Escolha:
- **Abrir o existente**: abre o lançamento que já existe, para completar (o mais comum);
- **Salvar mesmo assim**: grava um novo lançamento, se for de fato outra observação.

A comparação do registro não diferencia maiúsculas nem acentos.

## Como lançar uma observação de higiene das mãos (Meta 05)
Tela: /monitoring/hygiene
Na tela da unidade, aba **Higiene das mãos**, toque em **Nova observação de higiene das mãos** ("Meta 05 · observe o profissional nos 5 momentos"). Preencha:
- **Categoria profissional \*** e **Data do monitoramento**;
- **Turno**: MATUTINO, VESPERTINO ou NOTURNO;
- **Usa adorno?** (anel, relógio, pulseira…): SIM ou NÃO;
- os 5 momentos: Antes do contato com o paciente; Antes de procedimento asséptico; Após risco de exposição a fluidos corporais; Após o contato com o paciente; Após contato com áreas próximas ao paciente. Em cada um marque **Água e sabão**, **Álcool gel** ou **Não higienizou**. Momento não observado fica vazio (toque de novo para desmarcar);
- **Técnica**: Correta, Incorreta ou Não se aplica.

A ficha mostra "Higienizou em X de Y". Desde 03/11/2026, a observação salva conta como concluída, mesmo com campos em branco. A exceção são as unidades do tipo UTI (o tipo é definido na tela Regras por unidade): nelas a observação só conta quando tem categoria, turno, adorno, técnica e pelo menos um momento; senão aparece "salva, mas incompleta".

## Como navegar entre pacientes e sair da ficha sem perder dados
Na ficha do paciente ou da observação (Monitoramento → unidade):
- No topo, as setas **Lançamento anterior** e **Próximo lançamento** mostram "Paciente X de Y" (ou "Observação X de Y") e passam para o vizinho da mesma unidade.
- Numa ficha nova aparece "N pacientes já lançados nesta unidade".
- **Voltar** retorna para a unidade (ou para o Painel, se veio de lá).

Se houver alterações não salvas e você tentar sair, abre "Sair sem salvar?" com "As alterações desta ficha ainda não foram salvas. Se sair agora, elas serão descartadas.". Escolha **Continuar na ficha** ou **Sair e descartar**.

## Como corrigir um lançamento de outra pessoa no monitoramento
Na ficha de um paciente ou observação lançado por outra pessoa, o gestor ou o administrador vê a ficha **só para leitura**, com "Achou algo errado? Corrija e justifique." e o botão **Corrigir**.

1. Clique em **Corrigir**. Aparece "**Modo correção.** Altere o que for preciso; ao salvar, você escreve a justificativa."
2. Faça as mudanças e clique em **Salvar correção** (ou **Cancelar correção** para desistir).
3. Na janela **Justificar correção**, confira a lista do que mudou (antes › depois), escreva a **Justificativa \*** e confirme em **Salvar correção**.

A justificativa fica no histórico do registro, com seu nome, a data e a hora. O colaborador só pode alterar os próprios lançamentos; a ficha de outra pessoa aparece para ele como "Este lançamento está disponível para leitura.".

## Quando a justificativa é obrigatória no monitoramento
No monitoramento, a janela de justificativa aparece ao salvar ou excluir um lançamento quando:
- **a unidade já foi enviada**: "A unidade já foi enviada. Explique o motivo desta alteração."; ou
- **o lançamento é de outra pessoa**: "Você está corrigindo um lançamento de [nome]."

Só não pede justificativa quando o próprio autor edita o seu lançamento antes do envio da unidade.

A justificativa precisa ter **pelo menos 5 letras e até 300 caracteres**. Se não tiver, aparece "Escreva uma justificativa com pelo menos 5 letras e até 300 caracteres." Exemplo de justificativa: "conferido no prontuário, a pulseira estava sem o registro".

## Como excluir um paciente ou observação do monitoramento
Na ficha de um lançamento já salvo (Monitoramento → unidade → paciente ou observação), clique em **Excluir**. Abre a janela **Excluir paciente** (ou **Excluir observação**), com a linha "Lançamento excluído: existia › excluído". Quando a justificativa é obrigatória (unidade já enviada ou lançamento de outra pessoa), escreva-a; confirme em **Excluir**.

Aparece "Paciente excluído." ou "Observação excluída.". A exclusão fica registrada no histórico e nas Correções do Painel. O botão só aparece para quem tem a permissão de excluir lançamentos e pode alterar aquela ficha.

## O que é o Histórico do registro na ficha
No fim da ficha do paciente ou da observação (Monitoramento → unidade), o **Histórico do registro** mostra cada salvamento que alterou o lançamento: quem, data e hora, o selo **Antes do envio** ou **Após o envio**, a **Justificativa** e a lista "pergunta · antes › depois".

O histórico guarda toda mudança nos dados do paciente (nome, registro, leito, datas), nas respostas, no "Não se aplica a este paciente" e a exclusão. A faixa no topo da ficha mostra Unidade, Monitoramento de (colaborador responsável no mês), Lançado por, Última alteração ("Sem alterações" quando não houve) e Situação.

## Como funciona o tablet sem internet
O colaborador de monitoramento pode lançar no tablet **sem internet**. A barra de conexão mostra:
- **Conectado · Tudo enviado ao sistema**;
- **Sem internet · Os lançamentos ficam guardados no tablet**;
- **N lançamentos guardados no tablet, aguardando envio**.

Sem conexão, ao salvar, o lançamento fica guardado no próprio tablet (aviso "guardado no tablet") e aparece na unidade com o selo **No tablet**. Quando a internet volta, o tablet envia sozinho e mostra "N lançamentos enviados ao sistema".

Para funcionar sem internet, o colaborador precisa ter aberto o sistema e as telas com internet antes, e não pode clicar em Sair. Se aparecer "Sem internet e sem cópia desta tela no tablet. Conecte-se e tente de novo.", aquela tela nunca foi aberta com internet nesse tablet. Se aparecer "Não foi possível guardar neste tablet. Libere espaço e tente salvar novamente.", o tablet está sem espaço.

## Como enviar agora os lançamentos guardados no tablet
Quando a barra de conexão mostra "N lançamentos guardados no tablet, aguardando envio" e o tablet está conectado, toque em **Enviar agora**. O tablet envia um a um e mostra "N lançamentos enviados ao sistema".

Se um lançamento for recusado pelo sistema (por exemplo, competência fechada), aparece "Um lançamento não pôde ser enviado:" com o motivo, e ele sai da fila. Se a conexão cair no meio, o que faltou continua guardado e é enviado depois.

Os lançamentos guardados ficam ligados à conta de quem lançou. Envie tudo antes de fechar a unidade: o envio da unidade fica bloqueado enquanto houver lançamentos no tablet.

## Como fechar e enviar o monitoramento da unidade
Na tela da unidade (Monitoramento → Meu monitoramento → Abrir unidade), no rodapé, clique em **Fechar e enviar monitoramento**. A janela mostra o progresso de cada meta e avisa:
- "Há metas abaixo da quantidade exigida. Você pode enviar e complementar depois.";
- a lista de lançamentos incompletos, quando houver (por exemplo, observação de higiene incompleta em UTI), que não contam no progresso (toque no nome para abrir e completar).

Clique em **Confirmar envio** (ou **Continuar lançando** para voltar). Aparece "Monitoramento enviado. Os números vão para o Dashboard quando a administração aprovar." e a situação muda para **Enviado com X de Y · aguardando aprovação**. Depois que o administrador aprova, a situação vira **Aprovado**.

O envio fica bloqueado sem internet ou com lançamentos guardados no tablet: "Conecte-se e envie todos os lançamentos do tablet antes de fechar o monitoramento." É possível enviar mesmo sem atingir a quantidade exigida.

## Posso enviar a unidade de novo ou corrigir depois do envio
Sim. Depois do envio, o botão da tela da unidade passa a ser **Enviar novamente**, que manda a unidade de novo para aprovação. Lançar, corrigir ou excluir depois do envio também é permitido, mas pede **justificativa**. Se a unidade já estava aprovada, a correção a devolve para **aguardando aprovação**: o Dashboard continua com os números aprovados até o administrador aprovar de novo.

Quem pode enviar: quem abre a tela Meu monitoramento e tem a permissão de envio. Para o gestor que não envia, o rodapé mostra "Enviado por [nome] em [data]. Abra um paciente para conferir; a correção pede justificativa." ou "[responsável] ainda não enviou. Você pode lançar e corrigir."

## O que significa Competência fechada no monitoramento
Quando o período do mês da unidade é fechado (em Cadastros Gerais → Períodos), a unidade aparece com cadeado e o selo **Competência fechada**. A partir daí:
- só o **Administrador** pode lançar, corrigir, excluir ou enviar;
- para os demais, o botão de novo lançamento some e o salvamento é recusado com "Competência fechada. Apenas o administrador pode corrigir.".

Se precisar corrigir algo de um mês fechado, peça ao administrador, ou peça para reabrir o período em Cadastros Gerais → Períodos.
