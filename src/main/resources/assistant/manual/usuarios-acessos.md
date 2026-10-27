# Usuários e Acessos
Tela: /users

## Para que serve a tela Usuários e quem pode abrir
A tela **Usuários** (menu Dashboard → Usuários) é onde se cadastram as contas do sistema, se troca o cargo de alguém, se define uma nova senha e se desativa ou reativa uma conta. Ela também mostra a seção **Permissão por Cargo**.

Só o **Administrador** abre a tela Usuários. Ela não pode ser liberada para Gestor nem para Colaborador.

No topo há dois filtros:
- **Buscar**: procura por nome ou e-mail;
- **Cargo**: mostra só Administrador, Gestor ou Colaborador de monitoramento.

Cada conta aparece com o nome, o cargo, o e-mail e, se estiver desativada, o selo **Inativo**. Se nada aparece, a mensagem é "Nenhum usuário encontrado para este filtro." ou "Nenhum usuário cadastrado.".

## Como cadastrar um novo usuário
Na tela Usuários (menu Dashboard → Usuários), clique no botão flutuante **Novo usuário**. Na janela "Novo usuário", preencha:
- **Nome**: de 1 a 120 caracteres;
- **E-mail**: um endereço de e-mail válido;
- **Senha**: entre 8 e 128 caracteres;
- **Cargo**: Administrador, Gestor ou Colaborador de monitoramento (vem marcado Gestor).

Clique em **Salvar**. Aparece "Usuário criado com sucesso".

Mensagens de erro comuns: "nome deve ter entre 1 e 120 caracteres", "deve ser um endereço de e-mail válido", "senha deve ter entre 8 e 128 caracteres" e "Cargo é obrigatório". Se o e-mail já está cadastrado, o erro aparece no campo E-mail.

Para quem vai lançar o monitoramento no tablet, escolha o cargo **Colaborador de monitoramento**: só pessoas com esse cargo aparecem na Distribuição do monitoramento. Depois de criar a conta, confira as telas liberadas na tela Acessos.

## Como editar um usuário ou definir uma nova senha
Na tela Usuários (menu Dashboard → Usuários), clique no lápis **Editar** na linha da pessoa. A janela "Editar usuário" permite mudar:
- **Nome**;
- **Cargo**;
- **Nova senha (opcional)**: deixe em branco para manter a senha atual. Se preencher, use de 8 a 128 caracteres.

O e-mail não pode ser alterado ("O e-mail não pode ser alterado."). Clique em **Salvar**; aparece "Usuário atualizado com sucesso".

Use esta opção quando alguém esqueceu a senha: defina uma senha nova aqui e passe para a pessoa, que depois pode trocá-la em Editar perfil, no rodapé do menu.

## Como desativar ou reativar um usuário
Na tela Usuários (menu Dashboard → Usuários):
- Para **desativar**, clique no ícone de pessoa riscada (Desativar usuário) e confirme em **Desativar**. A pessoa deixa de conseguir entrar no sistema. A conta continua na lista, com o selo **Inativo**, e pode ser reativada.
- Para **reativar**, clique no ícone de reativar na linha da conta inativa e confirme em **Reativar**. A pessoa volta a conseguir entrar.

Você não consegue desativar a sua própria conta (o botão não aparece na sua linha). Contas desativadas não aparecem para escolha como colaborador na Distribuição do monitoramento.

## O que é a Permissão por Cargo
Na tela Usuários (menu Dashboard → Usuários), a seção **Permissão por Cargo** mostra um bloco para cada cargo (Administrador, Gestor, Colaborador de monitoramento), com a contagem "X de Y" permissões. Clique no cargo para abrir a lista.

As permissões são agrupadas por assunto (por exemplo Setores, Períodos, Indicador de conformidade, Total de notificações, Lançamentos do monitoramento) e cada uma tem uma ação: Ver, Criar, Editar, Excluir, Criar em lote, Alterar status, Gerenciar ou Enviar. Cada chave liga ou desliga a permissão para todo o cargo.

As permissões controlam as **ações** dentro das telas (por exemplo, se aparece o botão de excluir). Quais **telas** cada cargo abre é definido na tela Acessos.

Algumas permissões do Administrador não podem ser desligadas, porque ninguém conseguiria desfazer a mudança. Se a chave estiver bloqueada, passe o mouse para ver o motivo. Se o servidor recusar a mudança, a chave volta ao estado anterior e aparece uma mensagem de erro.

## Para que serve a tela Acessos
Tela: /acessos
A tela **Acessos** (menu Dashboard → Acessos) define quais telas cada pessoa abre. Só o **Administrador** abre esta tela. Ela tem duas abas:
- **Por cargo**: vale para todos do cargo (Gestor ou Colaborador);
- **Por pessoa**: libera ou bloqueia telas só para uma pessoa.

O Administrador abre sempre todas as telas ("Administrador · Sempre"). As telas Usuários e Acessos são marcadas "Somente administrador" e não podem ser liberadas para outros cargos.

A mudança vale a partir da próxima tela que a pessoa abrir. O menu dela atualiza quando a página é recarregada.

## Como liberar uma tela para um cargo inteiro
Tela: /acessos
No menu Dashboard → Acessos, fique na aba **Por cargo**. As telas aparecem agrupadas por sistema (Dashboard, Monitoramento, Cirurgia Segura, Parto Seguro). Em cada tela há uma chave para **Gestor** e outra para **Colaborador**.

Ligue a chave para liberar a tela para todo o cargo, ou desligue para bloquear. Aparece "Tela atualizada para o cargo.". Quem não tem ajuste por pessoa abre exatamente as telas marcadas para o seu cargo.

Observação: mesmo que a Central da Cirurgia Segura ou a Central do Parto Seguro estejam ligadas para o Colaborador, o colaborador é sempre levado para "Meus lançamentos" ao tentar abrir a Central.

## Como liberar ou bloquear uma tela só para uma pessoa
Tela: /acessos
No menu Dashboard → Acessos, abra a aba **Por pessoa** (ou, na tela Usuários, clique no link **Acessos** na linha da pessoa, que já abre esta aba com ela escolhida).

1. Use **Buscar por nome ou e-mail** e escolha a pessoa no campo **Pessoa**. Administradores não aparecem, porque já abrem tudo.
2. Para cada tela, escolha uma das opções: **Segue o cargo** (mostra entre parênteses se o cargo está Liberada ou Bloqueada), **Liberar** ou **Bloquear**.
3. Cada linha mostra o resultado em "Efetivo: Liberada" ou "Efetivo: Bloqueada".

Aparece "Acesso desta pessoa atualizado.". O quadro **Ajustes desta pessoa** lista as telas em que ela está diferente do cargo.

## Como desfazer os ajustes de uma pessoa
Tela: /acessos
No menu Dashboard → Acessos, aba **Por pessoa**, escolha a pessoa. No quadro **Ajustes desta pessoa**, clique em **Voltar a seguir o cargo**. Todas as telas dela voltam para a opção "Segue o cargo", e ela passa a abrir exatamente as telas do cargo.

Se o quadro diz "Nenhum ajuste diferente do cargo.", a pessoa já segue o cargo em todas as telas. Para ajustar só uma tela, use o botão "Segue o cargo" naquela linha.

## Como saber se a pessoa entrou no sistema (último acesso)
Na tela **Usuários**, embaixo do e-mail de cada pessoa aparece "Último acesso há X (data às hora)". O sistema grava o horário quando a pessoa entra e enquanto ela fica com a tela aberta (a sessão se renova sozinha). O registro começou em 27/10/2026: quem não entrou desde então aparece com "Sem acesso registrado desde 27/10/2026". Para o monitoramento, a tela **Aprovar monitoramento** também mostra, em cada unidade, em quantos dias houve lançamento e quando foi o último.
