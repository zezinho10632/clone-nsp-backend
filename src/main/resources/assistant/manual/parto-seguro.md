# Parto Seguro
Tela: /parto-seguro

## Para que serve o sistema Parto Seguro
O sistema **Parto Seguro** registra o checklist do parto cesáreo em cinco momentos e mostra a adesão. Ele tem três telas no menu:
- **Central**: indicadores de preenchimento e de conformidade (não abre para o colaborador);
- **Novo checklist**: preencher um checklist;
- **Lançamentos**: a lista de checklists (para o colaborador, aparece como **Meus lançamentos**).

Os dados vêm do formulário 2026 (importado) e dos checklists lançados no sistema. A meta de conformidade é **80%**.

## Quais são os momentos do checklist do Parto Seguro
Tela: /parto-checklist
O checklist do parto cesáreo (menu Parto Seguro → Novo checklist) tem a etapa **Dados do parto** ("Data e paciente") e cinco momentos:
1. **Sign in**: antes da anestesia;
2. **Time out**: antes da incisão;
3. **Sign out**: antes da saída da sala;
4. **Pós-parto**: recuperação pós-parto;
5. **Assinaturas**: assinaturas do checklist.

Há perguntas de SIM/NÃO, a estratificação de risco para perda sanguínea / HPP (Baixo, Médio ou Alto risco, no Sign in), as categorias profissionais presentes em sala e as assinaturas (condutor, enfermeira, anestesiologista, cirurgião). Perguntas marcadas "Registro do parto (não conta na conformidade)" só registram o que aconteceu.

## Como preencher um checklist do Parto Seguro
Tela: /parto-checklist
No menu Parto Seguro → Novo checklist:
1. Em **Dados do parto cesáreo**, confira a **Data do parto \*** (vem com a data de hoje; sem ela aparece "Informe a data do parto"). Opcionais: Data da coleta, Iniciais da paciente (ex.: M.S.A) e Registro.
2. Clique em **Salvar e ir para Sign in** e responda. Repita nos momentos seguintes. No Sign out ficam os campos "Quantificação da perda sanguínea (mL)" e "Perda sanguínea · IC".
3. No último momento, clique em **Concluir checklist**.

Ao salvar aparece "Checklist salvo". Ao concluir com itens vazios: "Salvo. Ainda há itens não preenchidos em: …". Completo: "Checklist concluído". O rodapé mostra "Salvo · X de Y itens preenchidos" ou "Checklist completo e salvo".

## O que é Preenchimento e Conformidade no Parto Seguro
O Parto Seguro mede duas coisas, no checklist e na Central:
- **Preenchimento** (Taxa de conformidade ao preenchimento) = itens respondidos ÷ total de itens do checklist × 100. Mede se o checklist foi preenchido.
- **Conformidade** (Conformidade das respostas) = SIM ÷ (SIM + NÃO) × 100, só nas perguntas que contam na conformidade. Mede se a resposta foi a esperada.

Um checklist é **100% preenchido** quando todos os itens têm resposta. Na lista, a situação pode ser 100% preenchidos, Preenchidos em parte ou Em branco. As cores comparam com a meta de 80%.

## Como usar a lista de Lançamentos do Parto Seguro
Tela: /parto-lancamentos
Em Parto Seguro → Lançamentos (ou Meus lançamentos, para o colaborador), cada checklist mostra competência, data do parto, paciente (iniciais), risco de HPP, quem coletou, o estado de cada momento, o preenchimento ("X de Y itens"), a conformidade e quantos NÃO teve.

Filtros: **Competência**, **Preenchimento** (Todos, 100% preenchidos, Preenchidos em parte, Em branco, Com algum NÃO), **Coletado por** e **Buscar** (iniciais, registro ou quem coletou). Clique no checklist para abrir; **Novo checklist** abre um em branco.

O colaborador vê e altera só os checklists que ele lançou; gestor e administrador alteram qualquer um.

## O que mostra a Central do Parto Seguro
Na **Central do Parto Seguro** (menu Parto Seguro → Central), escolha **De**, **Até** e **Coletado por**. O topo mostra:
- **Checklists lançados** (completos, em parte e em branco);
- **Taxa de conformidade ao preenchimento** (itens preenchidos de todos os checklists);
- **Conformidade das respostas** (SIM das respostas, meta de 80%);
- **Checklists 100% preenchidos**;
- **Perda sanguínea quantificada** (quantos partos com registro em mL, média e maior valor).

Abas: **Visão geral** (lançamentos por mês, momentos, itens menos preenchidos, menor conformidade, preenchimento de cada checklist e quem coletou), **Indicadores**, **Mês a mês** e **Equipe e registros** (risco de HPP, categorias presentes em sala, assinaturas e registros do parto). A Central não abre para o colaborador.

## Como exportar a planilha do mês do Parto Seguro
Na Central do Parto Seguro (menu Parto Seguro → Central), clique em **Exportar planilha do mês**, escolha o **Mês** e clique em **Baixar planilha**. A planilha traz os checklists do parto daquele mês. Aparece "Planilha do mês baixada". Se der erro, a mensagem aparece na própria janela.

Os meses oferecidos são as competências que têm checklists (as mesmas dos filtros De e Até da Central). Como a Central não abre para o colaborador, a exportação é feita pelo gestor ou pelo administrador. Para ver os checklists um a um, use a tela Lançamentos.
