# Visão geral do sistema
Tela: /inicio

## O que é o NSP Dashboard
O NSP Dashboard é o sistema do Núcleo de Segurança do Paciente (NQSP). Ele reúne quatro sistemas, que aparecem na tela inicial "Meus sistemas":

1. **Dashboard**: indicadores, Série Histórica, Raio-X, cadastros, carregamento de planilhas, usuários e auditoria. É onde fica o painel "Gestão à Vista".
2. **Monitoramento**: lançamento do monitoramento das metas de segurança nas unidades (pacientes e higiene das mãos), feito no tablet ou no computador, com painel, campos das metas e distribuição.
3. **Cirurgia Segura**: checklist da cirurgia por momentos (Sign in, Time out, Sign out e Assinaturas) e a Central com os resultados.
4. **Parto Seguro**: checklist do parto cesáreo por momentos e a Central de adesão.

Cada pessoa só vê as telas que foram liberadas para o cargo dela ou para ela, na tela Acessos (menu Dashboard → Acessos, só para o administrador).

## Como entrar no sistema (login)
Tela: /login
Na tela de entrada ("Bem-vindo de volta"), preencha **E-mail** e **Senha** e clique em **Entrar**.

Mensagens que podem aparecer:
- "Informe o e-mail" ou "E-mail inválido": o campo E-mail está vazio ou não tem o formato de e-mail.
- "Informe a senha": o campo Senha está vazio.
- "Erro de rede ao fazer login": o computador ou tablet está sem conexão com o sistema. Confira a internet e tente de novo.
- "Sessão expirada. Faça login novamente.": a sessão anterior acabou; basta entrar de novo.

Depois de entrar, pode abrir a janela "O que mudou?" com as novidades da versão; clique em **Fechar** para seguir. Em seguida o sistema abre a tela inicial "Meus sistemas". Se a senha não for aceita, peça ao administrador para conferir sua conta na tela Usuários.

## Tela inicial Meus sistemas
Tela: /inicio
Depois do login, todos entram pela tela **Meus sistemas**. No topo aparecem a saudação ("Bom dia", "Boa tarde" ou "Boa noite"), o seu nome, o seu cargo, o botão de tema e o botão **Sair**.

A tela tem dois grupos:
- **Meus sistemas**: os sistemas em que você tem pelo menos uma tela liberada. Clique no cartão para abrir a primeira tela liberada daquele sistema.
- **Outros sistemas**: os sistemas sem nenhuma tela liberada para você. Eles aparecem com cadeado e o texto "Acesso do administrador" e não abrem.

Se aparecer "Você ainda não tem telas liberadas. Procure o administrador.", nenhuma tela foi liberada para você ainda. O administrador libera telas no menu Dashboard → Acessos.

Para voltar a esta tela de qualquer lugar, use o item **Meus sistemas** no topo do menu lateral.

## Como funciona o menu lateral
O menu lateral (barra azul à esquerda) mostra o logo, o item **Meus sistemas** e, abaixo do nome do sistema aberto, só as telas daquele sistema que você pode abrir.

- No computador, a seta no topo do menu recolhe ou expande o menu. Recolhido, ele mostra só os ícones.
- No celular ou tablet em pé, o menu fica escondido: toque no botão de menu no canto do cabeçalho para abrir e em "Fechar menu" para fechar.
- No rodapé do menu ficam o seu nome e e-mail, o botão de tema, o lápis **Editar perfil** e o botão **Sair**.

No sistema Dashboard, o menu tem: Dashboard, Série Histórica, Cadastros Gerais, Indicadores, Notificações, Changelog, Carregar planilha, Usuários, Acessos, Auditoria, Raio-X e Modo automático. No Monitoramento: Painel do monitoramento, Campos das metas, Distribuição e Meu monitoramento. Em Cirurgia Segura e Parto Seguro: Central, Novo checklist e Lançamentos (para o colaborador, "Meus lançamentos"). Cada pessoa vê só os itens liberados.

## Cargos do sistema e o que cada um faz
O sistema tem três cargos, que aparecem na tela Usuários:
- **Administrador**: abre todas as telas, sempre. É o único que abre Usuários e Acessos, e o único que corrige o monitoramento depois que a competência foi fechada.
- **Gestor**: abre as telas liberadas para o cargo Gestor ou liberadas só para ele.
- **Colaborador de monitoramento** (na tela inicial aparece como "Colaborador do monitoramento"): é quem lança o monitoramento no tablet e os checklists. Nunca abre a Central da Cirurgia Segura nem a Central do Parto Seguro; ao tentar, é levado para "Meus lançamentos".

Quais telas o Gestor e o Colaborador abrem é decidido pelo administrador na tela Acessos (menu Dashboard → Acessos). Por isso, se você não vê uma tela, peça ao administrador para liberá-la.

Além das telas, algumas ações dependem de permissões do cargo (por exemplo, criar ou excluir um lançamento). Essas permissões ficam na tela Usuários, na seção "Permissão por Cargo".

## O que significa Acesso negado
Tela: /access-denied
A mensagem **"Acesso negado · 403 — Você não tem permissão para acessar este recurso."** aparece quando você tenta abrir uma tela que não está liberada para você (por exemplo, por um link salvo ou enviado por outra pessoa). Clique em **Voltar à página inicial** para ir para Meus sistemas.

Para conseguir acesso, peça ao administrador. Ele libera a tela para o seu cargo ou só para você no menu Dashboard → Acessos. A mudança vale a partir da próxima tela que você abrir; o menu atualiza quando a página é recarregada.

As telas Usuários e Acessos são exclusivas do Administrador e não podem ser liberadas para outros cargos.

## Como trocar entre tema claro, escuro e do navegador
O botão de tema fica no rodapé do menu lateral e no topo da tela Meus sistemas. Cada clique troca o tema na sequência:
1. Tema do navegador (segue a configuração do computador ou tablet);
2. Tema escuro;
3. Tema claro;
e volta ao tema do navegador.

Ao passar o mouse, o botão diz qual é o tema atual e para qual vai no próximo clique (por exemplo, "Tema escuro · clique para o tema claro"). No Dashboard, o painel Gestão à Vista mantém o visual próprio.

## Como editar meu nome ou trocar minha senha
No rodapé do menu lateral, clique no lápis **Editar perfil** (ele aparece com o menu expandido). Abre a janela "Editar perfil" com:
- **Nome**: obrigatório, até 120 caracteres;
- **Nova senha**: opcional. Se preencher, a senha precisa ter entre 8 e 128 caracteres ("senha deve ter entre 8 e 128 caracteres").

Clique em **Salvar**. Aparece "Perfil atualizado com sucesso". Para não mudar nada, clique em **Cancelar**.

O e-mail não pode ser alterado por aqui. Se você esqueceu a senha e não consegue entrar, o administrador pode definir uma nova senha na tela Usuários (lápis de editar → "Nova senha (opcional)").

Ao trocar a sua senha, você continua conectado no aparelho em que trocou; nos outros aparelhos a sua conta sai na hora e pede a senha nova.

## Como ver meus dispositivos e sair dos outros aparelhos
No rodapé do menu lateral, clique no lápis **Editar perfil**. Embaixo do nome e da senha fica a lista **Meus dispositivos**: os aparelhos em que a sua conta está aberta, com o navegador, o último uso e o IP. O selo **Este aparelho** marca o que você está usando agora.
- **Encerrar**, na linha de outro aparelho, tira a sua conta só dele.
- **Sair dos outros aparelhos** mantém só o aparelho atual.

Use isso quando você entrou num computador ou tablet de uso comum e esqueceu de clicar em Sair. Se você não reconhece um aparelho da lista, encerre e troque a sua senha.

## Como sair do sistema
Para sair, clique no botão **Sair** no rodapé do menu lateral ou no topo da tela Meus sistemas. O sistema volta para a tela de login.

No tablet do monitoramento, o colaborador que já entrou uma vez com internet consegue reabrir o sistema mesmo sem conexão, porque o tablet guarda quem estava conectado. Ao clicar em Sair, essa sessão é encerrada e será preciso entrar de novo com internet. Por isso, antes de uma ronda sem internet, não saia da conta no tablet.

## Changelog e a janela O que mudou
Tela: /changelog
A tela **Changelog** (menu Dashboard → Changelog) mostra o "Histórico de novidades e melhorias do NSP Dashboard": cada versão com a data e a lista do que mudou. A versão mais recente aparece primeiro.

Depois do login, se houver uma versão que você ainda não viu naquele computador ou tablet, abre a janela **"O que mudou?"** com as novidades. Clique em **Fechar** para continuar; ela não aparece de novo para a mesma versão no mesmo aparelho.

## O aviso A última edição foi feita há
Nas telas Indicadores e Notificações (menu Dashboard), abaixo dos filtros, pode aparecer o aviso **"A última edição foi feita … por …"**, por exemplo "há 8 horas por" e o nome de quem editou. Ele mostra quem mexeu por último nos lançamentos do setor e do período escolhidos. Ao passar o mouse, aparece a data e a hora exatas ("Última edição em …").

Se o aviso não aparece, não há edição registrada para aquele setor e período. O histórico completo de quem fez cada alteração fica na tela Auditoria (menu Dashboard → Auditoria).
