# Regras por unidade
Tela: /monitoring/sector-rules

## Para que serve a tela Regras por unidade
A tela **Regras por unidade** (menu Monitoramento → Regras por unidade, logo depois de Campos das metas) tem na própria página o título **"UTI e perguntas do tablet, por unidade"**. Ela mostra, para cada unidade, duas regras do monitoramento e deixa o administrador mudá-las sem pedir alteração ao desenvolvedor. As duas colunas são **"UTI ou enfermaria?"** e **"Perguntas no tablet"** (Padrão ou Neonatal).

Quem abre: quem tem a tela Campos das metas liberada em Acessos (é a mesma permissão).

## Qual é o efeito do tipo da unidade (UTI ou Enfermaria)
Na coluna **"UTI ou enfermaria?"** da tela Regras por unidade, o tipo muda duas coisas:
- Na Meta 05 (higiene das mãos): em **UTI**, a observação só conta como completa com profissional, turno, adorno, técnica e pelo menos um momento; em **Enfermaria**, observação salva já conta. O % de adesão é calculado do mesmo jeito nos dois.
- No Boletim, a linha "Fonte:" da Meta 05 sai **SCIRAS** nas UTIs e **NQSP** nas demais.

Antes o sistema adivinhava pela palavra "UTI" no nome da unidade; agora o tipo é escolhido na tela.

## Qual é o efeito das perguntas no tablet (Padrão ou Neonatal)
Na coluna **"Perguntas no tablet"**, escolhe-se qual conjunto de perguntas a unidade usa na ficha do tablet: **Padrão** (as perguntas de sempre) ou **Neonatal** (as perguntas de recém-nascido: Meta 02 neonatal, escala de PEWS e a Meta 7.1). Na migração, as regras que antes eram fixas no código foram gravadas como estavam: UTI NEONATAL, UCINCO e UCINCA sempre neonatais; 3A desde 10/2026; 3B desde 11/2026. Nenhum número mudou na troca.

O texto das perguntas de cada conjunto continua sendo editado em **Campos das metas**.

## Como achar uma unidade na tela Regras por unidade
Em cima da tabela há a busca **"Procurar unidade"** e os filtros **Todas · UTI · Neonatal · Falta confirmar**, cada um com a contagem de unidades. O filtro "Falta confirmar" só aparece quando existe alguma unidade assim. Abaixo aparece "Mostrando as N unidades." ou "Mostrando X de N unidades.". Unidades que fogem do padrão (UTI, Neonatal) aparecem com selo; a mudança já agendada aparece como "vira Neonatal em dezembro/2026".

## Como ver como era a regra num mês anterior
Escolha o mês em **"Ver como era em…"**. A tela mostra a faixa **"Você está vendo como era em [mês]."** e a tabela com as regras daquele mês. Para sair, clique em **"Voltar para o mês atual"**. Escolhendo um mês futuro, a faixa diz "Você está vendo como vai ficar em [mês].".

## Como mudar a regra de uma unidade
Na tela Regras por unidade (menu Monitoramento → Regras por unidade):
1. Clique no valor da regra, na linha da unidade. Abre uma janela com a pergunta da regra ("UTI ou enfermaria?" ou "quais perguntas aparecem no tablet?"). O valor que vale hoje vem com o selo **"É o que vale hoje"**.
2. Escolha o novo valor.
3. Em **"A partir de qual mês?"**, escolha **Este mês**, **Mês que vem**, **Outro mês…** (aí se escolhe o mês na lista) ou **Desde sempre**. "Desde sempre" só existe na primeira vez que a regra é definida na unidade.
4. Confira **"Como vai ficar"** (veja a seção do ensaio) e clique no botão **"Gravar: [valor] a partir de [mês]"** (ou "Gravar: [valor] desde sempre").

Os meses anteriores ao escolhido continuam com a regra antiga; nada é recalculado para trás. Ao gravar aparece a mensagem de sucesso, por exemplo "Pronto. A 3C passa a usar as perguntas Neonatal a partir de dezembro/2026. Novembro/2026 e antes continuam como estavam.", e a linha alterada fica destacada por alguns segundos.

## O que é o ensaio "Como vai ficar" antes de gravar a mudança de regra
Antes de gravar, a janela mostra **"Como vai ficar"**: o que vale até o mês anterior (não muda) e de que mês em diante passa a valer o novo valor. Quando há lançamentos que mudam, aparece um **aviso amarelo**: os lançamentos daquele mês passam a ser contados com a regra nova no Painel e no Boletim; o Dashboard só muda quando o mês for aprovado. Se você escolher o valor que já vale naquele mês, a janela diz "Nada muda".

## Por que a mudança de regra não deixa gravar (mês aprovado)
Se algum dos meses afetados já foi **aprovado** (já foi para o Dashboard), aparece um **aviso vermelho** ("[mês] já foi aprovado e não pode mais mudar.") e o botão de gravar fica desligado, para não alterar número que a diretoria já viu. Clique no botão **"Usar [mês seguinte]"** do aviso, que troca o mês pelo primeiro depois do último aprovado, ou escolha você mesmo um mês posterior em "A partir de qual mês?".

## Onde vejo quem mudou a regra e quando
Toda mudança fica na **Auditoria** (recurso "MonitoringSectorRule") e no histórico da regra, dentro da janela, em **"Ver mudanças anteriores"**, com o valor, o mês de início, quem mudou e quando. "regra original" indica a regra gravada na migração pelo Sistema.

## O que fazer quando a unidade nova aparece com "Falta confirmar"
Uma unidade cadastrada depois dessa mudança ainda não tem o tipo definido e aparece na tabela como **"Falta confirmar (parece UTI)"** ou **"Falta confirmar (parece enfermaria)"**, pela sugestão do nome. Até alguém confirmar, o sistema continua usando essa sugestão. Clique na linha: a janela abre com a sugestão já marcada ("Sugestão pelo nome da unidade: …. Confirme ou troque."). Confirme ou troque o valor e grave; a marca "Falta confirmar" some. Se a unidade for neonatal, defina também a coluna "Perguntas no tablet".
