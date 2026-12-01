# Distribuição do monitoramento
Tela: /monitoring/distribution

## Para que serve a tela Distribuição do monitoramento
A tela **Distribuição do monitoramento** (menu Monitoramento → Distribuição) define, para cada mês (competência), **quem monitora cada unidade** e **quantos pacientes ou observações são exigidos em cada meta**. Sem distribuição, a unidade não aparece em Meu monitoramento nem no Painel.

Regras:
- cada unidade tem **um só colaborador responsável por mês**;
- só aparecem para escolha usuários ativos com o cargo **Colaborador de monitoramento**. Se não houver nenhum, aparece "Nenhum usuário com o cargo "Colaborador de monitoramento". Cadastre em Usuários.";
- as quantidades são o número de pacientes (metas 01, 02, 03, 06 e 07) e de observações (Meta 05).

A tela também tem os botões **Carregar planilha**, para trazer a planilha preenchida no tablet, e **Cargas feitas e desfazer**, para ver e desfazer as cargas. No topo, a **faixa do mês** mostra, por exemplo, "Novembro 2026: 5 unidades · 3 lançando · 1 para aprovar · 1 aprovada"; cada parte é um link para a tela certa. No Painel, o administrador chega aqui pelo botão "Distribuição do mês".

## Como distribuir uma unidade para um colaborador
Na tela Distribuição (menu Monitoramento → Distribuição):
1. Escolha a **Competência** (o mês) no seletor do topo.
2. Na última linha da tabela, escolha a **Unidade** e o **Colaborador responsável** e clique em **Acrescentar**. A linha entra com as quantidades padrão: 15 por meta e 20 na Meta 05.
3. Ajuste as quantidades de cada meta (M01 a M07), de 0 a 200.
4. Clique em **Salvar** na linha da unidade. Aparece "Distribuição salva.".

Cada linha precisa ser salva. Enquanto houver mudança não salva, aparece "Há alterações não salvas. Salve cada unidade para confirmar a distribuição." Ao trocar de mês ou sair com mudanças, o sistema pede confirmação.

Erros: "Informe as seis metas com quantidades de 0 a 200", "Quantidade deve ser inteira", "Selecione um colaborador de monitoramento ativo".

## Como trocar o responsável de uma unidade no mês
Na tela Distribuição (menu Monitoramento → Distribuição), troque o colaborador no campo **Colaborador** da linha da unidade e clique em **Salvar**.

Se a unidade já está com outro colaborador no mês, abre a janela **Trocar responsável**: "Cada unidade tem um só colaborador por mês. A troca conserva os lançamentos e o envio." Clique em **Trocar responsável** para confirmar.

Os lançamentos já feitos continuam na unidade, com o nome de quem lançou.

## Como dar acesso adicional a uma unidade para outro colaborador
Na tela Distribuição (menu Monitoramento → Distribuição), abaixo de cada unidade há **Acesso adicional à unidade (N)**. Abra e marque os colaboradores que também devem ver e lançar naquela unidade no mês, além do responsável. Depois clique em **Salvar** na linha da unidade.

Só aparecem colaboradores de monitoramento ativos. O responsável continua sendo um só; o acesso adicional serve, por exemplo, para cobrir uma folga.

## Como copiar a distribuição do mês anterior
Na tela Distribuição (menu Monitoramento → Distribuição), escolha a competência nova e clique em **Copiar do mês anterior**. A janela pergunta "Copiar as unidades, os responsáveis e as quantidades do mês anterior para esta competência?". Clique em **Copiar**. Aparece "Distribuição atualizada.".

O botão fica desabilitado se houver alterações não salvas na tela. Depois de copiar, ajuste o que mudou no mês e salve cada linha alterada.

## Como retirar uma unidade da distribuição do mês
Na tela Distribuição (menu Monitoramento → Distribuição), clique na lixeira **Retirar unidade do mês** da linha. A janela **Remover unidade** pergunta "Remover [unidade] desta competência? Só dá para remover unidade sem lançamentos, correções nem envio; se já tiver, troque o responsável." Clique em **Remover**.

Se a unidade já tem lançamentos ou envio, o sistema não remove e responde "Unidade com lançamentos ou envio não pode ser removida; troque o responsável". Nesse caso, use a troca de responsável.

## Como carregar a planilha do tablet na Distribuição
Na tela Distribuição (menu Monitoramento → Distribuição), clique em **Carregar planilha** ("Colocar no sistema a planilha que foi preenchida no tablet") e escolha o arquivo .xlsx. O sistema lê a planilha **sem gravar nada** e abre a janela "Carregar planilha do monitoramento", com o nome do arquivo, quantos pacientes e observações da Meta 05 foram lidos e em quantas unidades ("Nada foi gravado ainda.").

Na prévia, confira:
1. a **Competência** (o mês dos lançamentos);
2. **Quem lançou** (o sistema sugere pela pessoa escrita na planilha, mostrada em "Na planilha:");
3. a **Unidade no sistema** de cada unidade da planilha;
4. o **Colaborador responsável**, quando pedido.

Com tudo escolhido, a prévia compara a planilha com o que já está no sistema: a coluna **No sistema** mostra, por unidade, quantos lançamentos são novos, quantos mudam e quantos já estão iguais, e a linha **Ao carregar** resume o total. Se tudo já estiver igual, aparece "Esta planilha já foi carregada" e o botão vira **Nada novo para carregar**.

Se a planilha tiver uma coluna que o sistema não conhece, a seção **O sistema não conhece esta coluna** aparece abaixo da tabela (veja "Como ensinar uma coluna nova da planilha do tablet"). Enquanto houver coluna sem resposta, o botão de carregar espera.

Depois clique em **Carregar X pacientes e Y observações**. Só esse botão grava. Aparece "Planilha carregada em [mês]" e a frase "Se esta carga saiu errada, abra Cargas feitas e desfazer e clique em Desfazer.".

## Como escolher a unidade de cada aba na prévia da planilha do tablet
Na janela "Carregar planilha do monitoramento" (Monitoramento → Distribuição → Carregar planilha), a tabela mostra cada unidade como está **Na planilha**, a **Unidade no sistema**, quantos **Pacientes** e **Meta 05**, e **Neste mês** (o responsável e "já enviada", ou "sem colaborador").

- O sistema sugere a unidade; quando não tem certeza, aparece "confira" ao lado do nome. Confira sempre.
- Para deixar uma unidade de fora desta vez, escolha **Não carregar agora**. Os lançamentos dela ficam de fora ("não foi carregada agora") e podem ser carregados depois.
- Toda unidade precisa de uma escolha; senão aparece 'Escolha a unidade de "…".'. É preciso carregar pelo menos uma unidade.

Quando o nome da planilha é diferente do cadastro, o sistema guarda a correspondência escolhida para as próximas planilhas.

## O que é Quem lançou e Colaborador responsável na planilha do tablet
Na janela "Carregar planilha do monitoramento" (Monitoramento → Distribuição → Carregar planilha):
- **Quem lançou**: a pessoa que preencheu a planilha. Os lançamentos ficam com o nome dela como autor. Precisa ser um usuário ativo ("Escolha quem lançou esta planilha.").
- **Colaborador responsável**: só aparece quando quem lançou **não** é colaborador de monitoramento (por exemplo, uma gestora) e alguma unidade ainda não tem colaborador no mês. O escolhido vira o responsável dessas unidades.

Se quem lançou é um colaborador e a unidade não tinha distribuição, ele vira o responsável. Se a unidade já é de outro colaborador, quem lançou ganha acesso adicional a ela, para continuar vendo e corrigindo o que lançou.

## Carregar a mesma planilha do tablet de novo duplica os lançamentos
Não. **Carregar o mesmo arquivo de novo atualiza, não duplica.** O sistema reconhece cada paciente pelo mês, pela unidade, pela pessoa escrita na própria planilha (coluna do responsável pelo lançamento) e pelo número de registro. Por isso, trocar o campo **Quem lançou** ao recarregar **não** cria pacientes repetidos: o paciente continua o mesmo. Para recarregar, mantenha a mesma competência e a mesma unidade.

Ao final aparece "Planilha carregada em [mês]: X lançamentos novos, Y atualizados, Z já estavam iguais" (e quantos ficaram de fora). Cada valor que mudou entra no histórico do lançamento e nas Correções do Painel com a justificativa "Planilha [arquivo] carregada de novo". Se a unidade já tinha sido enviada, os indicadores do mês são recalculados.

Lançamentos excluídos no sistema não são recriados ("Lançamento excluído no sistema; não foi recriado").

## Pontos para conferir e erros ao carregar a planilha do tablet
Na janela "Carregar planilha do monitoramento" (Monitoramento → Distribuição → Carregar planilha), a seção "**N pontos para conferir**" lista avisos com aba, linha, unidade e paciente; "linhas não entram" indica as que ficaram de fora. Exemplos:
- "Linha sem número de registro do paciente; não entrou";
- "Registro … repetido nesta aba; a segunda linha não entrou";
- "Data de admissão (…) depois da data do monitoramento (…); confira na planilha";
- "Observação sem nenhum momento preenchido; entra incompleta";
- "[unidade] está com [mês] fechado; nada desta unidade entrou".

Se o período do mês não existir para a unidade, ele é criado. Erros que impedem a leitura: "Não foi possível abrir a planilha; envie o arquivo .xlsx original" e, quando o arquivo é de outro sistema (por exemplo, a planilha da Cirurgia Segura), "Esta planilha não é a do monitoramento das metas: ela não tem as abas META 01 a META 07". Use **Ver todos** para a lista completa e **Carregar outra** para outro arquivo.

## Como ensinar uma coluna nova da planilha do tablet
Tela: /monitoring/distribution
Quando a planilha tem uma coluna que o sistema não conhece, a janela "Carregar planilha do monitoramento" mostra a seção "O sistema não conhece esta coluna" (ou "estas colunas"). Cada coluna aparece com o título da planilha e até 3 exemplos de resposta (SIM, NÃO...); texto livre nunca aparece, só "e outros textos".
1. Em cada coluna, abra **Qual pergunta é a coluna X?** e escolha a pergunta da meta a que ela corresponde, ou **Não usar esta coluna**. A linha confirma o que a escolha faz ("Vai para: 4. Alergia" ou "Não será usada") e o ensaio abaixo é refeito na hora.
2. Enquanto houver coluna sem resposta, o botão **Carregar** fica desligado.
3. Ao carregar, a escolha é lembrada: nas próximas planilhas a coluna é reconhecida sozinha e aparece em "Reconhecidas porque foram ensinadas". A resposta da coluna entra no lançamento; antes dessa escolha ela se perdia, com o aviso "Colunas não reconhecidas".

Para ver ou esquecer o que foi lembrado, clique em **Cargas feitas e desfazer** e abra a aba **Colunas ensinadas**. **Esquecer** pede confirmação e diz que os lançamentos já carregados não mudam; na próxima carga o sistema volta a perguntar. Quem pode carregar planilha pode ensinar e esquecer. Fica na Auditoria só quem fez e a quantidade, sem o conteúdo.

## Como ver as cargas feitas e desfazer uma carga da planilha do tablet
Tela: /monitoring/distribution
O botão **Cargas feitas e desfazer**, ao lado de "Carregar planilha", lista cada carga gravada (o ensaio não conta): arquivo, meses, quem carregou, quando e quantos lançamentos foram novos, atualizados, ficaram iguais ou não entraram. A carga mais recente que ainda vale tem o selo "Última carga". Quem pode carregar planilha pode desfazer.
1. Clique em **Cargas feitas e desfazer** e, na carga errada, em **Desfazer**.
2. A janela "Desfazer esta carga?" mostra, sem mudar nada, frases como "Vai apagar 12 lançamentos que esta carga criou.", "3 lançamentos voltam ao que eram antes da carga.", "1 fica como está porque foi corrigido depois." e "1 fica como está porque a unidade já foi aprovada ou o mês está fechado.". Se o lançamento foi mexido na tela depois da carga, ele fica como está.
3. Clique em **Desfazer esta carga**. Aparece "Carga desfeita: 12 apagados e 3 voltaram ao que eram." (as partes mudam conforme o caso). Para desistir, clique em **Voltar**.
Unidade já aprovada (já no Dashboard) não é mexida: o lançamento fica e a janela avisa. Uma carga desfeita continua na lista com o selo "Desfeita" e não pode ser desfeita de novo. Desfazer vai para a Auditoria só com o número da carga e as contagens, sem nomes de pacientes. Os números do Painel, da Aprovação, do Boletim e do Dashboard só mudam pelos lançamentos que voltam ou saem.

## Como carregar a planilha do tablet pelo assistente
No assistente (botão redondo no canto da tela), clique no clipe ao lado da caixa de texto e escolha a planilha .xlsx do tablet. O sistema lê a planilha sem gravar nada e o assistente monta a **Ficha de carregamento**: mês, quem lançou e a unidade do sistema de cada unidade da planilha.

Você pode corrigir conversando, por exemplo: "quem lançou foi a Ana", "ENFERMARIA GASTRO é o 2A - GASTRO", "EME. PED não carregar agora" ou "a responsável é a Bia". Quando o assistente não tem certeza de um nome, ele pergunta em vez de adivinhar.

Depois clique em **Conferir e carregar**: abre a mesma janela "Carregar planilha do monitoramento", já preenchida, mostrando o que é novo, o que muda e o que já está no sistema. **Só grava quando você clica em Carregar** nessa janela. Disponível para quem pode abrir a Distribuição.


## Como aprovar o monitoramento antes de ir para o Dashboard
Tela: /monitoring/approval
Onde eu aprovo o monitoramento do mês? No menu Monitoramento → **Aprovar monitoramento**. É aqui que o administrador aprova o monitoramento do mês de cada unidade.
Pedido da reunião de 26/10/2026: nada do monitoramento vai para o Dashboard sem a conferência do administrador. A tela **Aprovar monitoramento** (menu Monitoramento → Aprovar monitoramento, só para quem distribui o monitoramento) mostra, no topo, a faixa do mês e o resumo (por exemplo "1 para aprovar · 3 lançando") e depois cada unidade do mês, **na ordem do que pede ação**: primeiro as que esperam aprovação, depois as que ainda estão lançando e por último as aprovadas. Cada unidade traz:
- o colaborador responsável e quem mais lançou na unidade;
- em quantos dias houve lançamento e quando foi o último (para ver se o monitoramento foi feito de fato);
- a situação: **Em andamento**, **Enviado com X de Y · aguardando aprovação** ou **Aprovado**;
- os números que vão para o Dashboard: Meta 1 Pulseira completa, Meta 2 Comunicação com o paciente, Meta 3 Medicação identificada, Meta 5 Higiene das mãos, Meta 6 Escala de risco de queda diária e pacientes avaliados na admissão, Meta 7 Escala de LP diária e avaliados na admissão, e os níveis de risco de queda (Alto, Médio, Baixo) e de LP (Muito alto, Alto, Moderado, Baixo, Sem risco).

Filtros: **Competência**, **Colaborador** (Edson, Maria, Joana...) e **Situação** (Aguardando aprovação, Aprovadas, Ainda não enviadas). **Ver pacientes** abre o Painel na aba Pacientes daquela unidade.

O endereço aceita o mês (`?competence=AAAA-MM`). Para aprovar, clique em **Aprovar e enviar ao Dashboard** e confirme. Aparece "[unidade] aprovada. O Dashboard de [mês] foi atualizado." com o link **Ver no Dashboard**, que abre o Dashboard naquela unidade, no ano e no mês da competência. Se alguém corrigir a unidade depois, ela volta para aguardando aprovação e o Dashboard fica com os números aprovados até a nova aprovação. As unidades enviadas antes de 27/10/2026 já estavam no Dashboard e aparecem como aguardando aprovação; aprovar de novo confirma os mesmos números.
