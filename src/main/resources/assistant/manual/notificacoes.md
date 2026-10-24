# Notificações
Tela: /notifications

## Para que serve a tela Notificações
A tela **Notificações** (menu Dashboard → Notificações) guarda, por setor e por mês, os números de notificações que aparecem no Dashboard e na Série Histórica. Ela tem seis abas:
- **Total**: total de notificações do mês e a taxa de crescimento do ano;
- **Auto-Notificações**: quantidade e percentual de auto-notificações;
- **Classificação**: quantidade por classificação;
- **Descrição**: quantidade por descrição;
- **Categoria Profissional**: quantidade por categoria profissional;
- **Eventos Adversos**: casos de eventos adversos e notificações relacionadas.

No topo escolha **Setor** e **Ano** (e o **Mês** nas abas Classificação, Descrição e Categoria Profissional). Sem setor e ano aparece "Selecione setor e ano para continuar.".

## Como corrigir o total de notificações de um mês
Na tela Notificações (menu Dashboard → Notificações), aba **Total**, escolha o Setor e o Ano. Cada mês aparece numa linha com o campo **Quantidade Total**. Altere o número e saia do campo (clique fora ou Tab): o valor é salvo sozinho e aparece "Alterações salvas.".

O mesmo vale para as abas **Auto-Notificações** (campos Quantidade e Percentual (%)) e **Eventos Adversos** (campos Casos e Notificações).

Atenção: nessas três abas o campo só fica editável nos meses que já têm registro, que normalmente entra pela tela Carregar planilha. Mês sem registro aparece desabilitado. Mês com período fechado aparece com 🔒 e também não aceita edição.

Abaixo das linhas, um contador mostra a soma do ano (por exemplo o total de notificações).

## Como definir a taxa de crescimento das notificações
Na tela Notificações (menu Dashboard → Notificações), aba **Total**, escolha Setor e Ano e clique em **Definir taxa de crescimento** (ou **Editar taxa de crescimento**, se já existe). Na janela "Taxa de crescimento — ano", preencha **Taxa de crescimento (%)**: comparada ao ano anterior, pode ser negativa (por exemplo 34 ou -12,5). Clique em **Salvar**; aparece "Taxa de crescimento salva.".

Quando existe uma taxa digitada para o setor e o ano, o Dashboard mostra essa taxa no painel de notificações recebidas. Sem ela, o Dashboard calcula a taxa comparando com o ano anterior.

Erro comum: "Digite um número, por exemplo 34 ou -12,5".

## Como lançar uma classificação, descrição ou categoria profissional
Na tela Notificações (menu Dashboard → Notificações), abra a aba **Classificação**, **Descrição** ou **Categoria Profissional**, escolha Setor, Ano e Mês e clique no botão flutuante (**Nova Classificação**, **Nova Descrição** ou **Nova Categoria**). Na janela:
- **Mês**;
- **Classificação** ou **Categoria profissional**: escolhida da lista de cadastro (só aparecem itens ativos). Na aba Descrição, a descrição é digitada (até 255 caracteres);
- **Quantidade**: número inteiro.

Clique em **Salvar**; aparece "Lançamento criado com sucesso.". O contador embaixo mostra quantos itens e quantas notificações há na seleção.

Se a classificação ou categoria não está na lista, cadastre-a antes em Cadastros Gerais.

## Como editar ou excluir um item de notificação
Na tela Notificações (menu Dashboard → Notificações), nas abas Classificação, Descrição e Categoria Profissional, cada item mostra o nome e "Quantidade: X".
- Clique no lápis **Editar** para mudar o nome ou a quantidade (o mês não muda) e em **Salvar**. Aparece "Alterações salvas.".
- Clique na lixeira **Excluir** e confirme. A janela avisa: "Excluir o lançamento de … (quantidade X)? Esta ação não pode ser desfeita.". Aparece "Lançamento excluído.".

Os botões só aparecem para quem tem a permissão correspondente (tela Usuários → Permissão por Cargo).

## Erros comuns ao lançar notificações
Na tela Notificações (menu Dashboard → Notificações), as mensagens mais comuns são:
- "Informe a quantidade" ou "A quantidade deve ser um número inteiro, sem sinal".
- "Selecione a classificação" ou "Selecione a categoria profissional": falta escolher o item.
- "Informe a descrição": na aba Descrição, o nome está vazio.
- "Este item já foi lançado neste mês. Edite o lançamento existente.": o mesmo item já existe no mês; use o lápis para alterar a quantidade.
- "Este período está fechado e não aceita lançamentos. Reabra-o em Cadastros Gerais › Períodos.".
- "[Mês] não tem período criado. Crie-o em Cadastros Gerais › Períodos.".
- "O percentual não pode ser negativo" ou "Digite um número, por exemplo 26,5": no percentual de auto-notificações.

## Por que a soma das descrições não bate com o total
O total de notificações do mês (aba Total) e a soma das descrições (aba Descrição) são lançados separadamente, na tela Notificações ou pela planilha. Se forem diferentes, o Dashboard mostra o aviso "As descrições somam X a mais (ou a menos) que o total de notificações em …" no painel de descrições, com o link **Ver no Raio-X**.

Para resolver, confira os dois números do mês no menu Dashboard → Notificações (aba Total e aba Descrição, com o mesmo Setor, Ano e Mês) e corrija o que estiver errado. O Raio-X (menu Dashboard → Raio-X) aponta essa diferença como achado de consistência, por unidade.
