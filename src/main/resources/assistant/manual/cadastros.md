# Cadastros Gerais
Tela: /registers

## Para que serve a tela Cadastros Gerais
A tela **Cadastros Gerais** (menu Dashboard → Cadastros Gerais) guarda as listas básicas usadas no resto do sistema. Ela tem quatro abas:
- **Setores**: as unidades do hospital;
- **Períodos**: os meses abertos para lançamento em cada setor;
- **Classificações**: as classificações de notificação;
- **Categorias Profissionais**: as categorias que notificam.

Os botões de criar, editar e excluir só aparecem para quem tem a permissão correspondente (tela Usuários → Permissão por Cargo).

## Como cadastrar, editar ou excluir um setor
Tela: /sectors
No menu Dashboard → Cadastros Gerais, aba **Setores**:
- **Cadastrar**: clique no botão flutuante **Novo setor**, preencha **Nome** e clique em Salvar. Aparece "Novo setor: criado com sucesso.".
- **Editar**: clique no lápis da linha, altere o nome e salve ("Alterações salvas.").
- **Excluir**: clique na lixeira e confirme.

Atenção ao excluir um setor: a janela avisa "Os períodos, indicadores e notificações deste setor serão apagados junto. Esta ação não pode ser desfeita.".

O nome é obrigatório ("Informe o nome") e pode ter até 120 caracteres ("O nome deve ter até 120 caracteres").

## O que é um período e por que ele é necessário
Tela: /periods
Um **período** é um mês de um ano para um setor (por exemplo, UTI X em março de 2026). Sem o período criado, o mês não aparece para lançar na tela Indicadores, a tela Notificações recusa o lançamento e a planilha mensal não grava os dados daquele setor.

Cada período tem uma situação:
- **Aberto**: aceita lançamentos e importação de planilha;
- **Fechado**: não aceita novos lançamentos nem importação de planilha.

Os períodos são vistos e criados no menu Dashboard → Cadastros Gerais, aba **Períodos**.

## Como criar os períodos de um ano
Tela: /periods
No menu Dashboard → Cadastros Gerais, aba **Períodos**:
1. Clique no botão flutuante **Novo período**.
2. Na janela, escolha o **Setor**, digite o **Ano** e escolha o **Mês inicial** e o **Mês final**.
3. Clique em **Salvar**.

Aparece "Períodos criados. Meses que já existiam foram mantidos.". Os meses que já existiam ficam como estavam.

Erros: "Selecione o setor", "Informe um ano válido" (ano entre 2000 e 2100) e "O mês inicial deve vir antes do final".

Para ver os períodos, escolha Setor e Ano: cada mês aparece com a situação (Aberto ou Fechado) ou "não criado". A tela Carregar planilha também oferece o botão "Criar períodos faltantes".

## Como fechar ou reabrir um período
Tela: /periods
No menu Dashboard → Cadastros Gerais, aba **Períodos**, escolha Setor e Ano. Em cada mês criado há o botão **Fechar** (período aberto) ou **Reabrir** (período fechado).

- **Fechar**: a janela pergunta "Fechar [mês] de [ano]? Um período fechado não aceita novos lançamentos nem importação de planilha." Confirme em **Fechar período**. Aparece "Período fechado.".
- **Reabrir**: confirme em **Reabrir**; o período volta a aceitar lançamentos. Aparece "Período reaberto.".

No monitoramento, a competência fechada aparece com cadeado "Competência fechada": a partir daí só o Administrador salva ou corrige lançamentos.

## Como cadastrar classificações e categorias profissionais
No menu Dashboard → Cadastros Gerais:
- Aba **Classificações**: botão flutuante **Nova classificação**.
- Aba **Categorias Profissionais**: botão flutuante **Nova categoria**.

Preencha **Nome** (obrigatório, até 120 caracteres) e salve. Para mudar o nome, use o lápis; para tirar da lista, use a lixeira.

Ao excluir uma classificação ou categoria, a janela avisa: "Ela deixa de aparecer para novos lançamentos; o histórico é preservado." Ou seja, os lançamentos antigos continuam valendo.

Essas listas são as opções da tela Notificações (abas Classificação e Categoria Profissional). A tela Carregar planilha também pode criar uma classificação ou categoria que veio na planilha, com o botão "Criar e resolver".
