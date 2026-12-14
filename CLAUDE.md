# clone-nsp-backend

API em Kotlin/Spring Boot, monólito modular, com arquitetura hexagonal/clean
pragmática.

**Sempre use a skill `spring-api-architecture-standard`**
(`.claude/skills/spring-api-architecture-standard/SKILL.md`) ao implementar,
revisar ou refatorar código deste projeto. Ela é a fonte da verdade; o resumo
abaixo é só para orientação rápida.

## Estrutura

Organize por contexto de negócio primeiro, depois pelo papel interno:

```text
src/main/kotlin/<base-package>/
  shared/            só itens pequenos e estáveis (Money, Email, DomainException, paginação...)
  <contexto>/
    adapter/         REST, mensageria, JPA, clientes HTTP, integrações externas
      rest/
        <X>Controller.kt
        <X>Mapper.kt
        request/     *Request
        response/    *Response
    usecase/         camada de aplicação (CQRS pragmático)
      command/       uma classe *UseCase por ação de escrita (CreateXUseCase)
      query/         leituras: uma classe *Query por pergunta (ListXQuery)
      port/          interfaces de persistência e sistemas externos (XRepositoryPort)
      authorization/ políticas de acesso/escopo (XOwnershipPolicy, CurrentUserProvider)
    domain/          entidades, enums, value objects, exceções, eventos de domínio, policy/
    config/          bootstrap do Spring do contexto, sem regra de negócio
```

Não existe pacote `application`: escrita, leitura, portas e autorização ficam
dentro do `usecase` do próprio contexto. A entrada de um use case é uma data
class simples (`AcceptProposalInput`), nunca um contrato REST ou de broker. O
sufixo `Command` é reservado para mensagens de broker em
`adapter/<broker>/commands`. Comportamento transversal (auditoria,
idempotência, preferências) pertence ao contexto dono do conceito e é exposto
como use case ou porta; não vai para `shared`.

Nada de pacotes globais `controller/`, `service/`, `repository/`, `utils/`,
`common/`, `helpers/`.

## Regras principais

- `domain` não depende de `adapter`, `usecase` nem `config`, e não importa
  Spring Web, SDKs de broker, HTTP, storage, notificação ou pagamento.
  Anotações JPA são aceitas.
- `usecase` não conhece `Request`/`Response` HTTP nem payloads de broker.
- `adapter` não decide regra de negócio; mappers só traduzem formatos.
- Fluxo do controller: `Request` → Mapper → UseCase → resultado → `Response`.
- Contratos REST: entrada termina em `Request`, saída em `Response`.
  Mensageria: `Event` (algo que aconteceu) e `Command` (intenção).
  **Nunca use o sufixo `DTO`.**
- Nada de `CommonService`, `BusinessService`, `ApplicationService` ou `*Service`
  genérico que esconda várias ações.
- Um contexto não manipula entidades internas de outro; use use cases expostos,
  fachadas, contratos públicos ou eventos.

## Fluxo de implementação

1. Identifique o contexto dono da regra.
2. Regra intrínseca ao negócio → comece pelo `domain`.
3. Crie um use case explícito para a ação.
4. Defina portas no `usecase` quando precisar de persistência ou integração.
5. Implemente os detalhes técnicos em `adapter` e os contratos lá dentro.
6. Configuração Spring em `config`.
7. Testes unitários para domain e use cases; testes de integração para
   adapters e persistência.

## Contexto do projeto

Este backend reproduz a API do site que estamos clonando (com permissão). Os
contratos e regras vêm da análise do site original (ver `../CLAUDE.md`), mas os
nomes e a modelagem seguem o padrão acima, não os do site original.

## Pedido de regra por unidade NÃO é código (23/11/2026 — Zezinho)

Se o Douglas pedir que uma unidade **seja UTI ou enfermaria**, ou **use as perguntas de neonatal ou as padrão**
(ex.: "a 3C agora é neonatal desde dezembro", "a UCINCO conta como UTI"), **não mude código nem crie migration**.
Isso é configuração que ele mesmo faz na tela **Monitoramento › Regras por unidade** (`/monitoring/sector-rules`, V35).
Responda no grupo, curto, com os 3 passos e o vídeo `gravacoes/tutorial-regras-por-unidade/tutorial-regras-por-unidade.mp4`
(mensagem pronta em `PASSAGEM-BOT.md`, seção 6.1). Se ele pedir que você faça por ele, explique que a mudança fica
registrada no nome de quem grava e ofereça acompanhar passo a passo. Só vira código um **tipo** de regra que a tela ainda
não tem (ex.: seta do 2B no Dashboard, metas 80/90/95); nesse caso, a regra nova entra como coluna da tela, não como `if`.

## Decisões

- 14/12/2026 — Douglas (sem migration, `answers` é jsonb sem constraint): **Cirurgia Segura, "NÃO PREENCHIDO" como resposta própria e conformidade nova, a partir da competência 2026-11**
  (até 2026-10 nada muda: nem número, nem dado). Respostas: SIM, NÃO, NÃO SE APLICA e NÃO PREENCHIDO. **Conformidade = SIM ÷ (Total − NÃO SE APLICA)**, Total = SIM + NÃO + N/A + NÃO PREENCHIDO
  (25 total, 6 N/A, 18 SIM → 18 ÷ 19 = 94,74%; os % continuam arredondados a 1 casa, como sempre: 94,7). Regra única em `SurgeryRules` (`UNFILLED`, `UNFILLED_FROM = "2026-11"`, `unfilledRule(competência)`,
  `kindOf(checklist, pergunta)`, `inForm`): pergunta de conformidade **sem resposta (null/vazio, desde que exista no formulário de origem) ou "NÃO PREENCHIDO"** conta como Não preenchido e entra no denominador; antes de 2026-11 vazio fica fora e
  o texto, se existir, vale NÃO. **A regra é por competência do checklist**, então estatística que mistura meses (por pergunta, momento, geral, unidade, HH/CC, mensal), `recordScore`, perfeitos
  ("Checklist 100%": Não preenchido impede, como o NÃO), Dashboard/Central, Boletim e exportação usam a mesma função. Perguntas de perfil (`info`) mantêm vazio fora. `SurgeryCount` e
  `SurgeryCountResponse` ganharam `unfilled` (contagem à parte; `empty` passa a contar só o vazio que ficou fora da conta, isto é, competência antiga ou pergunta `info`); a Central mostra a coluna "Não preenchido".
  **Dados já gravados não são alterados**: vazios de novembro/dezembro passam a contar como Não preenchido só pela regra de cálculo; o NÃO que veio de "NÃO PREENCHIDO" em novembro não dá para separar sem a planilha
  (o Douglas desfaz a carga em "Cargas feitas e desfazer" e recarrega). **Importação (Forms)**: competência >= 2026-11 grava `NÃO PREENCHIDO` para o texto (e variações de `UNFILLED`) e deixa a célula vazia como está
  (não grava texto para vazio: a recarga do mesmo arquivo continua igual e o cálculo já conta); o aviso por linha vira "Pergunta 2, 2.1 veio sem resposta; contado como Não preenchido" (vale para vazio e para o texto,
  só em pergunta de conformidade que se aplica e tem coluna na planilha). Assinaturas: só texto "não preenchido" nas quatro células → as quatro ficam NÃO PREENCHIDO; com alguma função real, as ausentes continuam NÃO.
  Competência <= 2026-10: decisão de 03/11 intacta (texto → NÃO, aviso "gravada como NÃO"). Segunda coluna da pergunta 15 continua só preenchendo quando a primeira não tem resposta real. A planilha anual não tem texto
  "não preenchido" (não mudou): célula vazia ou não reconhecida segue em branco e conta pela regra de cálculo. **Tela**: pergunta em branco ao salvar não grava nada (vazio = Não preenchido pelo cálculo, sem obrigar o preenchimento);
  `SurgeryRules.validate` aceita o texto "NÃO PREENCHIDO" para um checklist importado ser salvo sem perder a marca.
  **Correção, decisão A do Douglas (14/12/2026, mesmo dia; sem migration): pergunta que NÃO existe na planilha de origem fica FORA da conta.** "Não preenchido" vale só para pergunta que existe no formulário e ficou sem
  resposta. A origem sai do que o checklist já guarda (`SurgeryChecklist.form`): origem diferente de `planilha` = **tela** (toda pergunta aplicável conta); `planilha` com id `A…` = **anual** (só `SurgeryAnnualQuestions.keys`,
  as do `PoiSurgeryAnnualSheetReader.LAYOUT`; um teste confere); `planilha` com id `P…` (ou outro) = **Forms** (só `SurgeryFormsQuestions.keys`: colunas numeradas 1 a 26 e as 4 assinaturas). Acesso, OPME, equip. anestésico,
  medicações, leito etc. vazios em checklist do Forms ficam fora, como até outubro. **Coluna ensinada**: o cálculo não consulta o catálogo de colunas ensinadas; por isso o leitor do Forms, em competência >= 2026-11, grava
  `NÃO PREENCHIDO` na pergunta de coluna ensinada (fora de `SurgeryFormsQuestions.keys`) cuja célula veio vazia, e `kindOf` conta o texto explícito sempre (conformidade). Condicional só quando a mãe é SIM (`applies`), como antes.
  `kindOf`, `recordScore`, `SurgeryStatisticsCalculator.count` (por pergunta, mês, HH/CC) e `pooled` (geral, momento, unidade, mês, perfeitos) e a exportação passam todos por `SurgeryRules.kindOf(checklist, pergunta)`.
  **Exportação do mês** (`ExportSurgeryMonthUseCase`): escreve "NÃO PREENCHIDO" só onde `kindOf` é `UNFILLED` (mesma regra; tela escreve em acesso/OPME, Forms não); até 2026-10 nada. Limite que sobra: checklist de planilha
  aberto e editado na tela continua `planilha` (a regra segue a planilha, não quem editou); o frontend mostra a conformidade ao vivo dele sem a regra nova (o número salvo é do backend); id de checklist migrado antigo
  que comece com "A" e seja `planilha` de competência >= 2026-11 seria lido como anual (não existe hoje: a migração só tem até 2026-10). Parto Seguro não muda. Testes fictícios: `SurgeryRulesTest` (25/6/18 na tela → 94,7;
  Forms 2026-11 com acesso/OPME vazios fora, pergunta do Forms vazia = Não preenchido; tela 2026-11 com acesso vazio = Não preenchido; anual; fronteira 2026-10/2026-11; momento, geral, setor, unidade, mês, por pergunta e
  perfeitos com a mesma regra), `SurgeryExportTest` (fronteira e Forms x tela), `SurgeryWorkbookImportTest` (ensaio e carga com vazio e "NÃO PREENCHIDO" em 2026-10 e 2026-11; assinaturas), `OpenApiSnapshotTest`.
  Manual do assistente: `cirurgia-segura.md`.
- 13/12/2026 — Zezinho/Douglas (sem migration): **planilha mensal modular**. O Douglas passa a subir só NOTIFICAÇÕES e EVENTOS ADVERSOS
  (metas e riscos vêm do monitoramento), às vezes na planilha antiga com METAS/RISCO meio preenchidas ou com lixo. `SpreadsheetPolicy.parse` lê
  cada bloco (NOTIFICATIONS, COMPLIANCE, FALL_RISK, PRESSURE_INJURY, ADVERSE_EVENTS) de forma independente: aba ausente, ou sem nenhuma linha de
  dado, é ignorada ("com dado" = linha com setor e algum valor; notificações = linha com SETOR NOTIFICADOR). Erro de conteúdo de um bloco
  (`BAD_NUMBER`, NOTIFICAÇÕES com linhas sem SETOR NOTIFICADOR → `MISSING_COLUMN`) NÃO é lançado na leitura: vira `ParsedSpreadsheet.problems`
  (`SpreadsheetBlockProblem`: bloco, field, message, kind) e o bloco conta como disponível. Erros do arquivo continuam lançados: nenhum bloco com
  dado (com problema conta como dado) → `EMPTY` (`SpreadsheetMessages.NO_DATA`, por `failMonthly`); só notificações e cara de lista do ano →
  `NOTIFICATION_LIST`. `SheetPeriod.detect` aceita qualquer uma das duas abas nula. Parâmetro multipart opcional `blocks` nas duas rotas
  `/files/spreadsheet-import{,/preview}` (nomes de `SpreadsheetBlock` por vírgula, sem caixa/espaços). Regra em `ParsedSpreadsheet.selection`:
  sem `blocks` = todos com dado e **estrito** (qualquer problema → o 1º na ordem do enum); com `blocks` = só os escolhidos com dado (escolhido sem
  dado é ignorado), problema de escolhido → o erro dele, de não escolhido não impede nada. O erro de problema é o 400 `VALIDATION_ERROR` de antes
  (mesmos field/message/kind) com `block` e `availableBlocks` no mesmo item de `details.fields` — a tela oferece "Carregar sem a aba X"
  reenviando `blocks` = disponíveis menos X. Nome desconhecido (`UNKNOWN_BLOCK`) ou escolha sem bloco com dado (`NO_SELECTED_DATA`, kind
  `EMPTY_SELECTION`, com `availableBlocks`) → 400 no campo `blocks`. O resolver chama `selection` logo após ler (validação antes da permissão,
  como antes). Prévia e gravação usam só as linhas escolhidas para setores, pendências, avisos, resumo (`existingRecords` e `existing`/`current`
  só dos escolhidos), permissões CREATE, gravação e lote de desfazer; bloco não escolhido não é tocado. Respostas ganham `availableBlocks`,
  `selectedBlocks` e `blockProblems` (`{block, field, message, kind}`, vazia sem problema); na gravação `blocks` segue com os cinco (não escolhidos
  com zero). `MONITORING_PRESERVED` igual. Testes fictícios: `SpreadsheetPolicyTest`, `SpreadsheetUseCaseTest`, `FilesRestContractTest`,
  `FilesAcceptanceTest` ("carga modular …", "planilha antiga com lixo em METAS …", "blocks …"). Manual do assistente: `carregar-planilha.md`.
- 04/12/2026 — Douglas (opção "B", sem migration): **apagar um checklist só** da Cirurgia Segura. `DELETE /surgery/checklists/{id}` (`SurgeryController`, operação
  `surgeryChecklistDelete`) → `DeleteSurgeryChecklistUseCase`, com a permissão `SURGERY_MONTH_DELETE` (a do Apagar mês, só ADMIN; sem permissão nova, sem tela nova).
  Guarda a cópia em `surgery_month_deletions` pelo mesmo `SurgeryMonthDeletionPort.archiveAndDelete` do apagar mês (competência e setor do checklist, `deleted_count` 1,
  `records` com a linha inteira; exclusão física na mesma transação). Auditoria `DELETE` com id do checklist, competência, setor e id da cópia; nunca iniciais, registro ou nome.
  Resposta `SurgeryChecklistDeleteResponse` (id, competência, setor, `backupId`), mensagem "Checklist apagado". Inexistente → 404; 403 antes do 404 (a permissão vem primeiro).
  **Mês fechado → 409 `PERIOD_CLOSED`**, pela mesma checagem que a carga e o desfazer carga usam (`SurgeryImportPeriodPort.closed`, com trava). Divergência no pedido: o texto dizia
  "como a edição pela tela recusa (`SaveSurgeryChecklistUseCase`)", mas esse use case NÃO confere mês fechado (nem a V30/o apagar mês); por isso a regra seguida foi a da carga.
  Testes fictícios: `DeleteSurgeryChecklistUseCaseTest`, `SurgeryAcceptanceTest` (admin 200, gestor e colaboradora 403, 404, mês fechado 409, cópia e auditoria), `OpenApiSnapshotTest`.
  Manual do assistente: `cirurgia-segura.md` ("Como apagar um checklist só da Cirurgia Segura"). Parto Seguro não muda.
- 23/11/2026 — Zezinho (migration V36 autorizada): cargas de planilha da Cirurgia Segura e do Parto Seguro ganham **desfazer carga**,
  **recarga que respeita a correção da tela**, **ensinar coluna** e **apagar mês** (substitui as migrations de zerar mês, V22/V27–V30).
  (1) Toda carga gravada (o ensaio não) cria um lote (`surgery_import_batches`/`birth_import_batches`: arquivo, setor da carga só na Cirurgia, meses em jsonb
  com as contagens, quem/quando, desfeito por/quando) e um item por checklist criado ou atualizado (`*_import_batch_items`: ação, competência, `previous` =
  linha inteira `to_jsonb` antes da gravação — só nos atualizados — e `saved_updated_at`). `GET /{surgery|birth}/import/batches`, `POST .../batches/{id}/undo/check`
  (ensaio) e `POST .../batches/{id}/undo` (uma transação, lote travado com FOR UPDATE): criado → apagado; atualizado → volta por `jsonb_populate_record`;
  `updated_at` diferente do gravado → fica (mudou depois); Cirurgia: mês fechado (o atual ou o anterior do checklist, `SurgeryImportPeriodPort`) → fica;
  sumiu → "já não existe". Lote já desfeito → 409 `IMPORT_ALREADY_UNDONE`. Permissão = a da carga (`@PreAuthorize` com as duas autoridades).
  Auditoria: `SURGERY_UPDATE`/`BIRTH_UPDATE` com lote, arquivo e contagens. (2) `screen_edited_at` em `surgery_checklists`/`birth_checklists`:
  `Save*ChecklistUseCase` marca quando um checklist de origem planilha é salvo pela tela; a carga o pula com o aviso "Checklist corrigido na tela depois
  da carga; mantido como está." Correções anteriores à V36 não são detectáveis (ficam sem marca). (3) Colunas ensinadas (`shared/spreadsheet/ImportColumns.kt`,
  `TaughtColumns.resolve`): o ensaio devolve `columns` (`canTeach`, `unknown` com até 3 exemplos só de respostas conhecidas + `otherValues`, `taught`, `pending`);
  parâmetro multipart `columns` (JSON título-normalizado → chave ou `ignore`) no preview/check/carga; gravado em `*_column_aliases` na carga e aplicado antes do
  reconhecimento normal; uma pergunta não recebe duas colunas (400 na escolha explícita; aviso no apelido lembrado). `GET .../import/columns`,
  `DELETE .../import/columns/{key}` (auditado). Cirurgia: só o leitor do Forms (alvo = 1ª chave do grupo do número; `ass_*` fora); o anual só lista as
  desconhecidas (`canTeach=false`; escolha → 400), porque lê por posição com títulos repetidos. Parto: alvos = perguntas + carimbo/nome/registro/data
  do parto/perda sanguínea. (4) Apagar mês: permissões `SURGERY_MONTH_DELETE` e `BIRTH_MONTH_DELETE` (só ADMIN; telas exclusivas de ADMIN
  `cirurgia-apagar-mes`/`parto-apagar-mes`); `GET /{surgery|birth}/months/{competence}/delete-check[?sector=]` (mesma conta da Central) e
  `DELETE /{surgery|birth}/months/{competence}?[sector=&]confirm=<competence>`: cópia jsonb em `*_month_deletions` antes de apagar, auditoria `DELETE`.
  Não confere mês fechado (a V30 também não). Em logs/auditoria só contagens, arquivo, mês e id do lote. Testes fictícios: `SurgeryImportBatchTest`,
  `BirthImportBatchTest`, `ImportBatchesMigrationTest` (Testcontainers). Manual: `cirurgia-segura.md`, `parto-seguro.md`.
  **Mesmo dia, depois da crítica de design (sem migration):** (a) confirmar o apagar mês passa a ser o mês por extenso — `MonthConfirmation`
  (`shared/spreadsheet`): o `delete-check` devolve `confirm` = "outubro de 2026" e o `DELETE` aceita esse texto sem diferenciar maiúsculas, acentos e
  espaços a mais; "2026-10" continua aceito (`MonthConfirmationTest`). (b) A coluna desconhecida que pode ser ensinada (já vem em `columns.unknown`) não é mais
  repetida em `issues` no Forms da Cirurgia e no Parto; o aviso fica só para a que não dá para ensinar e na planilha anual (`canTeach=false`). (c) Avisos que
  citam coluna usam a LETRA (Forms e anual da Cirurgia, como o Parto) e frases simples: "Coluna Y repete a pergunta 15. O sistema usa a primeira e só olha esta
  quando a primeira está vazia. Não precisa fazer nada.", "… não é de nenhuma pergunta do checklist e fica de fora da carga.", "Resposta não reconhecida na coluna L.
  Ficou em branco; se precisar, corrija na planilha e carregue de novo."; saíram "catálogo" e "não incorporada" (também em `TaughtColumns`).
  Adendo (23/11/2026, antes e depois): `/preview`, `/check` e a gravação da carga devolvem `changes` (os **atualizados**, com o que muda em cada um); `undo/check` e `undo` devolvem `restoredChanges` (hoje → como volta a ficar, lido do registro anterior guardado no lote por `ImportBatchPort.previous`) e `deletedItems` (quem será apagado). Tipos em `shared/spreadsheet/ImportChanges.kt` e `shared/web/ImportChangesResponse.kt`; o que muda é calculado por `SurgeryChecklistDiff` e `BirthChecklistDiff` com os mesmos campos que decidem "atualizado". Limite de 50 por lista (`total` + `truncated`). Identificação só por iniciais, data, setor/unidade e linha da planilha. Registro, complementos escritos do Parto, nomes das assinaturas e datas erradas da Cirurgia saem como `textHidden = true`, sem valor. É resposta de tela para quem tem a permissão de carregar: **nunca** ponha essas listas em auditoria ou log (a auditoria continua só com contagens).
- 22/11/2026 — Zezinho (migration V35 autorizada): as regras por unidade do monitoramento saem do código e viram configuração.
  Tabela `monitoring_sector_rules` (unidade, regra, valor, "vale a partir de", quem e quando); regras `UNIT_TYPE` (UTI ou Enfermaria) e
  `QUESTION_PROFILE` (Padrão ou Neonatal) em `MonitoringSectorRules`/`MonitoringSectorRule`/`MonitoringSectorRuleKind`
  (`monitoring/domain/MonitoringSectors.kt`). A regra em vigor num mês é a mais recente com início até ele; "desde sempre" só na primeira
  definição. Use cases `ListMonitoringSectorRulesQuery` e `SetMonitoringSectorRuleUseCase`; rotas `GET /monitoring/sector-rules?competence=`,
  `POST .../{sectorId}/{rule}/check` (ensaio: meses afetados e lançamentos de cada um) e `PUT .../{sectorId}/{rule}`, com a permissão
  `MONITORING_FIELDS_MANAGE`. Mudança que alcança mês já aprovado é recusada; mês não aprovado passa a ser lido com a regra nova; tudo vai
  para a Auditoria (recurso `MonitoringSectorRule`). `MonitoringUnitResponse` e `MonitoringEntriesResponse` ganharam `profile` e `intensiveCare`
  já resolvidos. A V35 gravou as regras antigas (neonatal fixo em UTI NEONATAL, UCINCO e UCINCA; 3A desde 10/2026; 3B desde 11/2026) e o tipo que
  o nome indicava, sem mudar nenhum número; unidade sem tipo definido ainda usa a sugestão pelo nome até alguém definir. Testes:
  `MonitoringSectorRulesTest`, `MonitoringSectorRuleUseCaseTest` e `MonitoringSectorRulesMigrationTest` (mesmo resultado do código antigo em
  vários meses); suíte com 755 testes, 0 falhas. Manual do assistente: `monitoramento-regras.md`.
- 17/11/2026 — Douglas (pedido "site caiu por RAM", sem migration): leitores de Monitoramento, Cirurgia (Forms/anual),
  Parto e planilha geral passam por `CompactWorkbook`: compactação StAX de células vazias em disco, corte só do fim vazio,
  POI por arquivo em `use`; fórmulas recalculadas, strings vazias preservadas e `CELL` usa o original para conservar estilos.
  Tomcat 50/5 threads e Hikari 5/2 conexões, sem lazy initialization. Medição fictícia antes/depois: picos medianos de heap 272,5→76,0 MiB (Monitoramento), 72,6→49,8 MiB (Forms) e 468,2→173,5 MiB (anual), com leitura mais rápida.
  Método, tempos, alocação, limites (heap local ≠ memória total do contêiner; sem flags JVM por MANIFEST) e testes em `docs/memoria.md`.
  Contratos, regras de importação, frontend e migrations inalterados.

- 13/11/2026 — Zezinho (pedido "faz a detecção de reuso de token"; migration V34 autorizada): **reuso de refresh encerra a sessão**. O refresh é de uso único; quando um
  **já trocado** reaparece, há duas cópias da sessão e não dá para saber qual é a legítima. `RefreshTokenUseCase` chama `RefreshReuseDetector.inspect`
  antes de responder `TOKEN_INVALID` (a resposta ao cliente não muda): passada a tolerância (`RefreshReusePolicy`, `refresh-reuse-grace-seconds`,
  `NSP_REFRESH_REUSE_GRACE_SECONDS`, padrão **30 s**), se a sessão ainda está ativa ela é encerrada pelo `SessionCloser` com motivo `TOKEN_REUSE`
  (`revoked_by` nulo) — o access e o refresh novos caem na requisição seguinte; os outros aparelhos da conta e a senha não mudam. Dentro da tolerância
  só recusa, como antes: cobre duas abas renovando juntas e a rede repetindo o pedido (o motivo que tinha deixado isto fora do escopo). O detector roda
  em transação própria (`REQUIRES_NEW`), porque a renovação lança e desfaz a dela. V34: `refresh_tokens.rotated_at` (hora da troca; `RefreshToken.rotate`
  no lugar de `revoke`), preenchido para os já trocados com a emissão do refresh seguinte da mesma sessão; nulo = em vigor ou invalidado junto com a
  sessão, e nesses casos nunca é reuso. Auditoria: `SESSION_REVOKE` em nome da **conta afetada** (`RegisterAuditEntryInput.onBehalfOf`, novo: ninguém
  está autenticado numa renovação), com o aparelho da sessão e o navegador/IP de quem reapresentou. `POST /auth/logout` com refresh trocado segue sem
  efeito. Limite conhecido: se quem copiou renovar primeiro e a pessoa reapresentar o antigo dentro dos 30 s seguintes, só há recusa (a pessoa faz login
  de novo e a cópia segue até a próxima detecção ou até alguém encerrar pela tela). Sem mudança de rota nem de contrato; frontend não muda.
  Testes fictícios: `IdentityDomainTest` (política), `SessionUseCasesTest` (detector), `IdentityCommandTest`, `AuditUseCaseTest`,
  `IdentityAcceptanceTest` ("criterio reuso …"), `RefreshTokenReuseMigrationTest`. Manual do assistente: `usuarios-acessos.md`.
- 13/11/2026 — Zezinho (plano aprovado; migration V33 autorizada): **dispositivos conectados**. Motivo: a conta admin do Douglas ficou aberta em
  aparelhos onde não devia e não havia como saber onde nem encerrar um aparelho. Cada login abre uma `UserSession` (`user_sessions`): aparelho
  (`device_id` = id aleatório do navegador, `user_agent`, `ip`), `created_at`, `last_seen_at`, `idle_expires_at` (validade do refresh em vigor),
  `absolute_expires_at` (teto) e quem/por que encerrou. O refresh continua de uso único e ganha `session_id`; o access carrega a claim `sid`.
  `JwtAuthenticationFilter` exige `sid` de sessão ativa do mesmo usuário: **encerrar vale na requisição seguinte** (antes o access sobrevivia até 30 min).
  Access sem `sid` (emitido antes da V33) é recusado e o navegador renova sozinho. A V33 cria uma sessão por refresh vivo (id = md5 do jti, sem aparelho;
  User-Agent/IP entram na renovação seguinte) — ninguém foi deslogado pela migration.
  **Duração (decisão "igual para todos"):** 7 dias sem uso (`nsp.security.refresh-token-ttl-days`, `NSP_REFRESH_TOKEN_TTL_DAYS`) e teto de 30 dias
  (`session-max-days`, `NSP_SESSION_MAX_DAYS`); `TokenProviderPort.issue(..., sessionId, notAfter)` corta a validade no teto. Sem regra por cargo.
  **Rotas:** `POST /auth/logout` (pública, corpo `{refreshToken}`: a prova é o refresh do aparelho, funciona com access vencido; sempre 204, sem auditoria);
  `GET /users/me/sessions`, `DELETE /users/me/sessions/{id}`, `DELETE /users/me/sessions` (as outras) — qualquer autenticado, inclusive colaborador
  (liberadas em `IdentitySecurityConfig`); `GET /sessions[?userId]`, `DELETE /sessions/{id}`, `DELETE /users/{id}/sessions` — `USER_UPDATE` +
  `UserManagementPolicy.canManage` (gestor não vê nem encerra sessão de ADMIN; mesma regra da troca de senha). Sem permissão nova no catálogo.
  `SessionCloser` é o único ponto que encerra (sessão + refresh). Troca da **própria** senha mantém o aparelho atual e derruba os outros; senha definida
  por outra pessoa, desativação e `active=false` derrubam todos. Auditoria: ação nova `SESSION_REVOKE` (recurso `Session`), só quando encerra sessão de
  outro aparelho/pessoa. `DeviceLabel` lê navegador e sistema do User-Agent só para exibição; IP vem de `CF-Connecting-IP`, depois `X-Forwarded-For`
  (`ClientDeviceResolver`) — dado informado pelo cliente, nunca usado para autorizar. `login`/`refresh` aceitam `deviceId` opcional; as respostas não mudam.
  Fora do escopo: limpeza de sessões antigas. (A detecção de reuso de refresh, que tinha ficado de fora, entrou no mesmo dia: entrada acima.)
  Testes fictícios: `IdentityDomainTest`, `IdentityCommandTest`, `SessionUseCasesTest`, `JwtTokenProviderTest`, `IdentityAcceptanceTest` ("criterio sessoes …"),
  `UserSessionsMigrationTest`. Manual do assistente: `usuarios-acessos.md` e `00-visao-geral.md`.

- 09/11/2026 — Douglas (opção "A", assinaturas do Forms no Boletim; sem migration): `PoiSurgeryWorkbookReader` mantém
  `collaborators` e também preenche `ass_condutor`, `ass_enfermeira`, `ass_anestesista` e `ass_cirurgiao` pelo TEXTO de
  qualquer coluna ASSINATURA 1..4, nunca pela posição. Comparação sem acento/caixa/espaços extras; aceita masculino/feminino,
  plural simples, CONDUTOR DA LISTA e ANESTESIOLOGISTA. Técnico/técnica de enfermagem sozinho NÃO significa condutor.
  Função presente → SIM; ausente → NÃO se alguma das quatro células estiver preenchida (inclui NÃO PREENCHIDO e variantes
  de 03/11); todas vazias → quatro respostas em branco. Valor desconhecido não marca SIM e gera aviso por linha
  "Assinatura não reconhecida: X". Responsável pela coleta não decide assinaturas. Recarga do mesmo arquivo preenche respostas
  antigas em branco com ids estáveis e preserva checklists da tela pela reconciliação existente. Leitor anual, catálogo,
  conformidade das outras perguntas, contrato e frontend inalterados. Testes fictícios em `SurgeryWorkbookImportTest`.
  Validação: `./gradlew test --offline --console=plain` passou com 693 testes, 0 falhas, 0 erros e 0 pulados, incluindo integração/Testcontainers.

- 09/11/2026 — Douglas (opção "B", sem migration): cada linha da Cirurgia Segura no mesmo arquivo é um checklist distinto,
  inclusive linhas anuais idênticas em todas as células. Substitui "Linha repetida no arquivo; não carregada" para essas ocorrências anuais.
  `PoiSurgeryAnnualSheetReader`: id = `A` + SHA-256(setor|registro|data procedimento|aba), como antes para a 1ª ocorrência;
  da 2ª em diante acrescenta `|2`, `|3` etc. à entrada do hash, na ordem das linhas da aba (mantém os 38 hex).
  Forms conserva o id por carimbo. Em ambos, a reconciliação usa apenas os checklists anteriores à carga, cada um no máximo uma vez
  (também quando igual); ids exatos de outras linhas ficam reservados para elas, antes de buscar pela chave clínica.
  Mantém chaves de 03/11 e 04/11, ambiguidade entre históricos disponíveis, proteção dos checklists da tela e mês fechado.
  Ensaio e carga usam a mesma regra; recarregar o mesmo arquivo iguala todas as linhas sem criar novamente, inclusive quando a primeira
  reconciliou com id histórico arbitrário. Testes fictícios: `SurgeryAnnualWorkbookImportTest` e `SurgeryWorkbookImportTest`.

- 09/11/2026 — Douglas (migration autorizada): V30 zera TODOS os checklists da Cirurgia Segura em `2026-10`, da planilha e da tela,
  por setor independentemente: HH somente com exatamente 33; CC somente com exatamente 35. Divergência → RAISE NOTICE e preserva aquele setor,
  sem impedir a limpeza do outro. Contagem igual à Central (`SurgeryPersistenceAdapter.list` → `SurgeryFilter.matches` → `SurgeryStatisticsCalculator`):
  competência gravada, todas as linhas, sem filtro de origem/completude ou exclusão lógica. Nomes normalizados sem acento/caixa pelos importadores
  (`HOSPITAL DO HOMEM`/`CENTRO CIRURGICO`) correspondem aos códigos HH/CC restritos pela V11; não usa `unit` nem IDs de setores.
  Exclusão física como V22/V29; respostas e colaboradores pertencem à linha, sem FKs dependentes. Lock como V29 estabiliza contagem e exclusão.
  Outras competências, setores e tabelas intactos; `audit_logs` imutável. V1–V29 inalteradas. Teste: `SurgeryClear202610MigrationTest`
  (Testcontainers, dados fictícios; 33/35, 32/35, 33/36, 32/36, controles de competência/setor/origem, datas diferentes, auditoria e reaplicação).

- 03/11/2026: V19 inclui as contas Assistente (bot do grupo), colaborador com
  acesso somente à Distribuição, e Zezinho (admin), por migration autorizada
  pelo Zezinho. Sem senha em texto no código: apenas os hashes BCrypt fornecidos.
  E-mail existente conserva seus dados e id, atualizando hash, ativação e data
  de atualização; os acessos do assistente são definidos pelo e-mail.

- 04/11/2026 — Douglas: Assistente lê relatórios e notificações, sem escrita. V23 liga à conta (mesmo e-mail da V19) as telas
  `dashboard` e `serie-historica` (pacotes só de leitura: DASHBOARD_VIEW, HISTORICAL_SERIES_VIEW, REPORT_VIEW, SECTOR_VIEW,
  PERIOD_VIEW, NOTIFICATION_GROWTH_RATE_VIEW); a Distribuição fica. Uma tela do sistema "Dashboard" também abre o portão de
  `IdentitySecurityConfig` (antes só havia Monitoramento, daí o 403 em tudo). `notificacoes` e `indicadores` NÃO são concedidas
  (misturam ver e editar); em vez disso `@RequiresPermission(orScreenPermission = "DASHBOARD_VIEW")` nos GET `/reports/notifications/*`,
  `/reports/self-notifications` e `/reports/indicators/*` aceita REPORT_VIEW + (permissão da tela OU DASHBOARD_VIEW). Escritas
  inalteradas. Fora do pedido: GETs próprios de CRUD (`/notifications/*/{id}`, `sum-check`) seguem exigindo a tela de origem.

- 10/11/2026 — Douglas (opção "B", migration autorizada, mesmo nível do Zezinho): Assistente lê o Painel do Monitoramento, só consulta. V31 liga à conta (mesmo e-mail da V19;
  idempotente; sem a conta, nada é inserido) a NOVA tela `monitoramento-painel-leitura` (`ScreenCatalog`, sistema Monitoramento, pacote só `MONITORING_PANEL_VIEW`). A tela
  `monitoramento-painel` NÃO é concedida: traz criar/editar/excluir lançamento. O portão de `IdentitySecurityConfig` não muda (`/monitoring/**` já é só autenticado; Monitoramento
  está em `OWN_GATE_SYSTEMS`, então a tela nova não abre o resto da API). Escopo: colaborador só enxerga as unidades distribuídas a ele; para o Painel (`GET /monitoring/panel`,
  todas as unidades e por unidade, com Meta 05 por categoria) quem tem a tela de leitura vê todas, via `MonitoringAccessPolicy.visibleInPanel/panelUnit` e `panel = true` em
  `ReadMonitoringSnapshotQuery` (só `GetMonitoringPanelQuery` usa). `visible`/`unit` NÃO mudaram, então lançar, corrigir, excluir, enviar, aprovar, "Usar no Dashboard" e Campos das
  metas seguem iguais (403 fora da distribuição ou sem a permissão). Outras contas inalteradas. Fora do pedido: a Distribuição que o Assistente já tinha (V19) dá
  `MONITORING_DISTRIBUTION_MANAGE`; se um dia ele for responsável/extra de uma unidade, aprovar e escolher "Usar no Dashboard" nela voltam a valer (regra antiga, não alterada).
  Teste: `AssistantMonitoringPanelAccessTest` (Testcontainers, dados fictícios; 200 no Painel, 403 em PUT entries, POST send/approve, PUT indicator-choice/fields).

- 03/11/2026 (LGPD, correção rodada 2): nomes de pacientes são gravados/exibidos
  apenas como iniciais por PatientInitials, inclusive importação e PUT offline.
  Cada parte contribui com a primeira letra sem acento; ignora de/da/do/das/dos/e,
  sem distinguir caixa. Pontuação separa partes: MARIA → M; M.R. e M R → MR;
  MR bruto → M. Não existe exceção para bloco maiúsculo. Na edição, nome enviado
  igual ao persistido conserva as iniciais (JSS → JSS); importação compara nome
  da planilha convertido com o persistido e registro. V20 converte o legado uma
  única vez pelo Flyway; não reaplicar manualmente a transformação. Autores,
  profissionais, colaboradores e responsáveis conservam nome inteiro.
  Iniciais pontuadas preservam a letra E (D.E. → DE; E. → E); E sem ponto é partícula.

- 03/11/2026 — Douglas: todo paciente gravado e não excluído conclui as metas
  01/02/03/06/07 aplicáveis, inclusive inteiramente em branco, em todas as unidades.
  Substitui a exigência das perguntas principais de 02/11. O repositório exclui
  registros removidos antes dos cálculos. Percentuais SIM/NÃO e Meta 05 não mudam;
  sem migration, vale para lançamentos antigos.
- 03/11/2026 (Carregar planilha da Cirurgia Segura): `POST /surgery/import/{preview,check}` (ensaio) e
  `POST /surgery/import` (grava), multipart `file`, aba "Respostas ao formulário 1". Permissão:
  `SURGERY_CENTRAL_VIEW` ou `MONITORING_DISTRIBUTION_MANAGE` (esta é a do assistente do site). Em
  `IdentitySecurityConfig` um matcher só para POST `/surgery/import`, `/surgery/import/preview` e
  `/surgery/import/check` (antes de `/surgery/**`) deixa o colaborador passar para o `@PreAuthorize` do controller, de
  modo que a conta do assistente (só a tela 'distribuicao') carrega a planilha; o resto de `/surgery/**` continua
  exigindo tela da Cirurgia Segura. O use case lê setores/períodos por portas internas, sem rota extra. Id estável =
  `P` + SHA-256(carimbo|registro|data do procedimento); nunca grava cada carimbo duas vezes. Linha só
  reconcilia com checklist de origem `planilha` (id igual, ou setor+registro+procedimento+iniciais únicos);
  checklist de origem diferente (lançado na tela) nunca é sobrescrito. Mês fechado não entra. Nome do
  paciente só como iniciais (PatientInitials); data de nascimento não é lida. Assinaturas e responsável pela
  coleta vão para `collaborators` (V21) com o nome.
  Rodada 3 (cabeçalhos reais, 50 colunas): colunas numeradas são mapeadas pelo NÚMERO do cabeçalho (espaços no
  fim ignorados), nunca pela posição nem por palavra-chave: 1→nome+sitio+procedimento, 2→termo_cir, 2.1→termo_anest,
  3→lateralidade, 4→alergia, 5→materiais, 6→atb_necessidade, 7→monitorizacao, 8→perda_sangue, 9→reserva_sangue,
  10→reserva_uti, 11→tev, 12→hipotermia, 12.1→aquecedor, 13→equipe+to_sitio+to_procedimento, 14→atb_60,
  15→esterilizacao, 16→cont_compressas, 17→cont_instrumentais, 18→cont_perfuro, 19→proc_realizado,
  20→so_compressas, 21→so_instrumentais, 22→so_perfuro, 23→biopsia, 24→problema_equip, 25→intercorrencia,
  26→cuidados_cir+cuidados_anest. O catálogo tem itens que o formulário não tem (ignorado, acesso, opme, equip_anest,
  medicacoes, vad, vad_equip, leito, biopsia_id): ficam em branco. Número fora da tabela ou coluna desconhecida vira
  aviso (linha 1) e não é incorporada.
  DECISÕES (ambíguas): (a) a pergunta 15 está em duas colunas ("… instrumentais " e "… instrumentais  2", quase
  sempre vazia): vale a primeira; a segunda só completa quando a primeira está em branco e gera um aviso único na
  linha 1. (b) A 13 ("Equipe completa… confirma sítio e procedimento") é uma só coluna no formulário e alimenta os 3
  itens do Time out (equipe, to_sitio, to_procedimento), como a 1 alimenta nome/sítio/procedimento. (c) "SE SIM,
  QUAL?" é o texto do sítio da pergunta 3: lido como parte dela e não gravado (o catálogo só guarda SIM/NÃO).
  (d) UNIDADE CIRURGICA = setor (HOSPITAL DO HOMEM → HH; CENTRO CIRURGICO → CC; outro valor rejeita a linha com
  aviso); UNIDADE HOSPITALAR = unidade de origem (1A, 1B, 1C, "UTI CIRURGICA" → "UTI CIRÚRGICA" do catálogo; vazio
  fica sem unidade, contado na qualidade dos dados). (e) CORRIGIDO em 03/11/2026 (Douglas, opção A): as colunas
  MES DA COLETA (46), DATA COLETA (44), REGISTRO 2 (47), DATA DO PROCEDIMENTO 2 (48) e CIRURGIA DE EMERGÊNCIA 2 (49) NÃO são
  auxiliares: o formulário do hospital mudou no fim de agosto/2026 e nas linhas novas REGISTRO, DATA DE NASCIMENTO e DATA DO
  PROCEDIMENTO vêm vazios. Linha "nova" = DATA DO PROCEDIMENTO vazia; linha com ela preenchida segue exatamente a regra antiga
  (competência = DATA DA COLETA, senão DATA DO PROCEDIMENTO; registro obrigatório). Linha nova: competência = MES DA COLETA (nome
  em português, sem acento/caixa) com o ano da DATA COLETA (ou do carimbo, se faltar) — OUTUBRO com coleta em novembro vale OUTUBRO
  do mesmo ano; MES vazio ou não reconhecido (este com aviso) → mês da DATA COLETA. Registro = REGISTRO, senão REGISTRO 2 (pode
  ficar vazio, gravado sem registro); data do procedimento = DATA DO PROCEDIMENTO, senão a 2 (pode ficar sem data; o modelo
  aceita); data da coleta gravada = DATA DA COLETA, senão DATA COLETA. Id estável continua P+SHA-256(carimbo|registro|procedimento)
  com os valores já resolvidos (vazio entra vazio; o carimbo diferencia linhas sem registro). A reconciliação por
  setor+registro+procedimento+iniciais só vale com registro preenchido. CIRURGIA DE EMERGÊNCIA (1ª e 2ª) continua sem campo no
  modelo (sem migration): é lida como conhecida, mas não gravada. (f) Respostas (DECISÃO DO DOUGLAS, 03/11/2026, rodada 4; não vem da migração
  inicial): "NÃO PREENCHIDO" e variações ("Não preenchido", "Nao informou", "NÃO INFORMOU", "NÃO INFORMADO") numa pergunta
  contam como NÃO (falha de preenchimento): são gravadas como NÃO, entram na conformidade (nas perguntas `conf`) e o
  checklist deixa de ser 100% conforme. Nas perguntas só informativas (`info`, como 4, 6, 8, 23-25) o NÃO não é falha. A
  procedência fica num aviso por linha no ensaio/carga ("Pergunta 2, 2.1 veio NÃO PREENCHIDO na planilha; gravada como
  NÃO"); o modelo (`SurgeryChecklist`) não tem campo de observação e criar um exigiria mudar a tela, então não se grava
  mais nada. Se a 2ª coluna da 15 trouxer resposta real, ela vale em vez do NÃO. "NEGA" na pergunta 4 (alergia) é
  resposta preenchida que significa "paciente sem alergia": gravada como NÃO, igual à tela ("Paciente tem alergia" =
  NÃO); `alergia` é `info`, então NEGA nunca vira falha. NEGA em outra pergunta e qualquer outro texto viram aviso por
  linha ("Resposta não reconhecida"). O surgery.json da migração inicial NÃO existe nesta máquina, então não foi possível
  conferir com a migração; a regra é decisão do Douglas e prevalece. Meses já migrados não são alterados.

- 05/11/2026 (Offline, Fase 4; sem migration): `PUT /monitoring/entries/{id}` aceita `baseUpdatedAt` opcional (o `updatedAt` que o aparelho copiou).
  Em `SaveMonitoringEntryUseCase` a conferência vem DEPOIS do no-op `old.data == entry` (repetir envio já aplicado não dá erro) e antes de gravar,
  histórico ou auditoria: base diferente de `old.updatedAt` → 409 `RECORD_CHANGED`, nada muda. Sem base, comportamento antigo. A regra está em
  `shared/domain/RecordVersion.requireBase`, para a Fase 5 reutilizar.

- 05/11/2026 (Offline, Fase 5; sem migration): os `PATCH` de Indicadores (`/indicators/{compliance,fall-risk,pressure-injury}/{id}`) e de Notificações
  (`/notifications/{totals,self-notifications,adverse-events,classifications,descriptions,professional-categories,growth-rates}/{id}`) aceitam
  `baseUpdatedAt` opcional, conferido com `shared/domain/RecordVersion.requireBase` (a mesma função da Fase 4) logo depois de ler o registro atual e,
  nos indicadores e nas notificações, DEPOIS da conferência de período fechado: base diferente de `updatedAt` → 409 `RECORD_CHANGED`, nada muda,
  sem auditoria. Sem base, comportamento antigo. O corpo do 409 de `RECORD_CHANGED` não traz o registro (o aparelho lê a rota do período);
  o de `DUPLICATE_RESOURCE` já traz o registro existente em `error.details.conflictingResource`, e é com ele que o aparelho decide se o `POST`
  reenviado já tinha sido aplicado (valores iguais) ou é conflito (valores diferentes). `POST` não mudou.
- 05/11/2026 — Douglas (pergunta da meta que vai ao Dashboard; V25, só tabela nova `monitoring_indicator_choices`): FLUXO REAL: lançamentos →
  `SendMonitoringUnitUseCase` (só marca `sent`, não grava indicador) → `ApproveMonitoringUnitUseCase` (`MONITORING_DISTRIBUTION_MANAGE`) chama
  `PublishMonitoringIndicatorsUseCase`, que roda `MonitoringCalculations.calculate` e entrega `result.complianceIndicator` a
  `WriteMonitoringIndicatorsUseCase` (indicador `COMPLIANCE` do período, com arredondamento de 1 casa de `rounded`). Escolha por unidade e
  competência (`PUT /monitoring/indicator-choice` `{competence, sectorId, meta, questionKey|null}`; null desfaz), PK (period_id, meta), com
  quem escolheu e quando; cada escolha/desfazer vai à auditoria (`MonitoringIndicatorChoice`). Vale para as Metas 01, 02 e 03
  (`MonitoringMetas.choosable`: completeWristband, patientCommunication, medicationIdentified). CORREÇÃO 1 (mesmo dia, Douglas): vale também para
  05, 06 e 07 (regras no fim deste item). Com escolha,
  `calculate(..., choices)` põe o % da pergunta (SIM ÷ (SIM+NÃO), mesmo `rounded`) no lugar do % da meta; sem escolha, ou se a pergunta
  escolhida saiu do % / não tem resposta válida no mês, volta ao % da meta (o indicador não some). `metas`/Painel/Boletim/exportação NÃO
  mudam (continuam com o % da meta inteira). Quem escolhe: `MONITORING_SEND` ou `MONITORING_DISTRIBUTION_MANAGE` (as do envio e da aprovação),
  dentro do escopo da unidade (`access.unit`; colaborador só nas suas). Unidade aprovada → 409 `MONITORING_UNIT_APPROVED`; mês fechado → 423
  (admin passa, como nas demais edições). Corrigir lançamento de unidade aprovada tira a aprovação (regra antiga), e aí a escolha pode
  mudar. O Dashboard só muda na aprovação: escolher/desfazer antes disso não grava indicador; `unit.indicatorChoices` volta em `/monitoring/panel`
  e `/monitoring/me`. Publicação e `ReadSentMonitoringComplianceQuery` leem só as escolhas da própria unidade/competência.
  Testes: `MonitoringIndicatorChoiceTest`.
  CORREÇÃO 1 — "Usar no Dashboard" em TODAS as metas (05/11/2026, Douglas; V25 ainda não publicada, então só o CHECK de `meta` passou a aceitar
  05/06/07; mesma tabela, mesma PK, mesmas permissões, aprovação/mês fechado e `online-only`; `choosable = all`). O que cada meta escolhe:
  Metas 06 e 07: qualquer pergunta que entra no % (`percentage`, ativa) ou a linha de admissão (`MonitoringMetas.admissionQuestion`: `escala_adm`
  / `risco_adm`, que não entra no %: vale o % de avaliados na admissão). DECISÃO (ambígua no pedido): a escolha troca o valor "da meta" no
  Dashboard, que hoje é a pergunta `diaria` (`fallRiskAssessment` / `pressureInjuryRiskAssessment`); o campo de admissão do Dashboard
  (`*RiskAssessmentAdmission`) NÃO muda. Sem escolha, ou escolha sem resposta válida no mês, continua a `diaria` (exatamente o que ia antes).
  Meta 05: a única opção é `adesao` (o % geral de adesão, `hygieneChoice`); categoria profissional e momento são recusados (400). A Meta 05 JÁ ia
  ao Dashboard (`handHygieneAdherence` = adesão geral, desde sempre), então marcar NÃO muda número nenhum: só registra a marca explícita (quem,
  quando, auditoria) e a mantém. Testes novos em `MonitoringIndicatorChoiceTest` (05, 06, 07; dados fictícios).
  CORREÇÃO 2 (06/11/2026, Douglas; sem migration, sem apagar dado): a linha de admissão (`escala_adm`/`risco_adm`) NÃO é mais escolhível nas Metas 06 e 07,
  porque o % de avaliação na admissão já vai sozinho ao campo de admissão do Dashboard (`*RiskAssessmentAdmission`). `PUT /monitoring/indicator-choice` com essas
  chaves → 400 `BAD_REQUEST` ("A avaliação na admissão da Meta 06 já vai direto para o Dashboard e não pode ser escolhida no lugar da escala diária").
  No cálculo (`MonitoringCalculations.riskIndicator`), uma escolha antiga já gravada com essas chaves é IGNORADA: vale como sem escolha (a `diaria`).
  A linha antiga continua na tabela `monitoring_indicator_choices` (e em `indicatorChoices` da resposta) sem efeito; desfazer/trocar a escolha a substitui.
  O que a frase "Escolhida por …" do card mostra é tarefa do frontend (ignora a escolha antiga). Metas 01, 02, 03 e 05 não mudam.

- 03/11/2026 — Douglas: V22 deixa 25 checklists de set/2026 no Hospital do Homem (21 excluídos ao acaso por md5(id)), só se havia 46

- 08/11/2026 — Douglas (opção "A"): V27 zera o Parto Seguro de 2026-10 (apaga TODOS os checklists da competência, da planilha e da tela) para ele recarregar a planilha.
  Só age se `birth_checklists` tiver exatamente 25 em `2026-10`; senão avisa (RAISE NOTICE) e não apaga nada. Outras competências e tabelas intactas; nenhuma tabela tem FK
  para `birth_checklists`; `audit_logs` é imutável e fica como está. Teste: `BirthClear202610MigrationTest` (Testcontainers, dados fictícios).

- 08/11/2026 — Douglas (segunda tentativa): a Central mostrava 40 em 2026-10 e a V27 (trava 25) não apagou nada; a V27 já rodou em produção e NÃO é alterada.
  V28 (`V28__birth_clear_2026_10_40.sql`) é igual à V27, mas com trava de 40: só apaga todos os `birth_checklists` de `2026-10` se a contagem for exatamente 40;
  outro número → RAISE NOTICE e nada apagado. Nenhuma outra competência ou tabela. Teste: `BirthClear202610x40MigrationTest` (40+3 em set → ficam 3; 39 → nada; V27+V28 com 40).

- 03/11/2026 — Douglas: Meta 05 conta toda observação salva como concluída, exceto em UTIs (nome com UTI), onde segue profissional+turno+adorno+técnica+momento

- 04/11/2026 (Carregar planilha, formato anual "CHECK LIST - CIRURGIA SEGURA 2026 JAN A DEZ"; pedido do Douglas): as mesmas rotas
  `/surgery/import{,/preview,/check}` aceitam também a planilha anual. Detecção: aba "Respostas ao formulário 1" → Forms
  (`PoiSurgeryWorkbookReader`); senão abas "MMM AAAA" (`PoiSurgeryAnnualSheetReader`, cabeçalho na linha 2, dados da linha 3); aba
  que não é mês é ignorada com aviso; nenhuma aba de mês → recusa. Competência = mês da aba (data do procedimento em outro mês: aviso
  por linha, mantém a aba). Linha sem REGISTRO e sem DATA DO PROCEDIMENTO é ignorada sem aviso. Colunas mapeadas por POSIÇÃO no bloco
  (blocos separados por coluna sem cabeçalho: Sign in, Time out, Sign out + as 4 assinaturas coladas ao Sign out) e conferidas pelo
  texto do cabeçalho (divergência vira aviso e a coluna não entra), porque há nomes repetidos. `ass_condutor/anestesista/cirurgiao/
  enfermeira` (Boletim) vêm das colunas ASSINATURA/ANESTESISTA/CIRURGIÃO/ENFERMEIRA; `ignorado` de PACIENTE IGNORADO. DECISÃO: o item
  `nome` (Nome confirmado) não tem coluna nessa planilha e fica em branco (não inventamos SIM), então o Sign in nunca fica "completo".
  "NÃO SE APLCIA" = NÃO SE APLICA; resposta desconhecida vira aviso. Iniciais: INICIAIS DO PACIENTE como está só se cada parte tiver 1 letra
  ("A.M.S.M.", "C M S") ou for uma palavra única de até 4 letras sem ponto ("AMSM"); qualquer outro caso ("ANA LIMA" → AL) passa por
  PatientInitials; vazia → NOME. Id estável = `A` + SHA-256(setor|registro|data procedimento|aba).
  Reconciliação: linha anual casa com checklist existente por setor+registro+data do procedimento (sem exigir iniciais, que podem
  diferir do Forms): origem planilha → igual/muda, nunca novo; origem tela → preservado com aviso. Parâmetro opcional `sector`
  (HH/CC, multipart) nas três rotas: outras linhas são puladas com um aviso agregado por setor (row 0, "N linhas de HOSPITAL DO
  HOMEM puladas"); a resposta traz `sectors` (linhas válidas por setor, antes do filtro) para a tela oferecer a escolha. Sem migration.

- 05/11/2026 (Carregar planilha do monitoramento, planilha do tablet do CHD; pedido do Douglas): (a) Títulos novos em `MonitoringWorkbookImport.headers`
  (comparados por `SameName.key`: acento, caixa, espaço duplo e plural não importam): Meta 01 "O PACIENTE USA PULSEIRA", "A PULSEIRA ESTÁ CORRETA",
  "PLACA DE IDENTIFICAÇÃO (CORRETA)"; Meta 03 "ALERGIAS SINALIZADAS EM PRONTUÁRIO", "PRESCRIÇÃO APRAZADA E CHECADA"; Meta 06 "ESCALA DE MEWS ADMISSÃO" e "…DIÁRIO".
  (b) Coluna com título na área de perguntas (antes de "RESPONSÁVEL…"; resumo à direita segue ignorado) que não casou gera UM aviso por aba, linha 0, não
  bloqueante: "Colunas não reconhecidas: …" (ex.: "ESCALA DE MEOWS OBSTÉTRICA", que não tem pergunta no sistema). (c) V24 (opção A do Douglas): Meta 01 ganha
  `placa_identificacao` ("Placa de identificação correta", yn, entra no %, ativa, não travada) logo após `pulseira_alergia`, como nova versão da configuração
  (versão+1, `updatedBy` nulo) com auditoria `UPDATE MonitoringFields` "M01: nova pergunta "Placa de identificação correta"" feita pelo usuário "Sistema"
  (`audit_logs.user_id` é NOT NULL: usa o UUID zero e e-mail `sistema`). Idempotente: se a última versão já tem a chave, nada acontece. O padrão só existe no
  SQL (V8): não há lista em código; `MonitoringFixtures.fieldsWithPlaca()` lê a pergunta da própria V24. (d) Recarga (`MonitoringWorkbookImport.reload`): a linha da
  planilha tem id estável; se o lançamento já existe, o resultado é o existente + o que a planilha traz preenchido. Branco na planilha NUNCA apaga (resposta já
  gravada ou editada na tela, "não se aplica", leito/datas); resposta diferente continua "muda" (a da planilha vence, com histórico de correção). O lançamento só é
  regravado se algo mudou. O ensaio e a gravação passam a devolver `filled` (por unidade e total) = lançamentos que ganham respostas que estavam em branco
  (também aparece na auditoria da carga). Lançamento excluído continua não recriado. Contrato: `filled` em `MonitoringImportResultResponse` e `…UnitCountResponse`.

- 07/11/2026 — Douglas (perguntas próprias das unidades neonatais; V26 autorizada, opção "A"): **perfil de perguntas**. A regra de qual setor usa qual perfil está num
  só lugar, `MonitoringProfiles.of(nome do setor)` (`domain/MonitoringSectors.kt`): UTI NEONATAL, UCINCO e UCINCA (nome sem acento, caixa e espaços; o frontend tem a
  mesma regra em `profileOfSector`, testada com a mesma tabela de nomes) usam `neonatal`; todos os demais, `standard` (nada muda neles: perguntas, %, Dashboard, Boletim,
  Painel). A configuração continua UMA só, versionada: `MonitoringFields` ganhou `neonatal` (`Map<meta, perguntas>`, vazio nas versões ≤ 25) ao lado de `metas` (padrão);
  salvar um perfil gera a versão+1 com o outro intacto (`revise(..., profile)`; `PUT /monitoring/fields` aceita `profile` = `standard` (padrão) | `neonatal`, mesmas regras de hoje:
  nunca apagar, travadas só texto; a mensagem de auditoria leva o prefixo "Neonatal · "). `GET /monitoring/fields` devolve `neonatal` sempre preenchido (sem perfil gravado,
  `profileMetas` devolve o padrão + Meta 7.1 vazia). `forProfile`/`forSector` entregam a "visão" (`metas` = o perfil), usada por lançamento (`SaveMonitoringEntryUseCase`, planilha),
  validação e escolha do Dashboard. Lançamentos antigos continuam válidos; chaves antigas nunca são apagadas (as perguntas que saem do perfil ficam desativadas).
  **V26** (idempotente: se a última versão já tem `neonatal`, nada muda; auditoria `UPDATE MonitoringFields` do usuário "Sistema", UUID zero, como a V24): copia o padrão da última
  versão e (1) Meta 02 = só 8 perguntas yn no % (`apresentam` reaproveitada, `testes`, `amamentacao_ordenha`, `vacinas`, `licencas_beneficios`, `cuidados_seguros_rn`, `uso_sog_sng`,
  `preparo_alta`), as demais (boletim, bioimagem, mudança e qualquer outra da gestão) desativadas depois delas; (2) Meta 06: textos "Escala de PEWS na admissão/diária" (chaves
  `mews_adm`/`mews_dia` e respostas iguais); (3) Meta 7.1 (`71`): 6 perguntas yn sem %. O padrão da V8/V24 não muda.
  **Meta 7.1** (`MonitoringMetas.careMeta = "71"`) é só para noção: fica fora de `MonitoringMetas.all/patient/choosable`, logo fora do Dashboard (`result`), da aprovação/publicação,
  do Boletim, de "Usar no Dashboard" (400), do progresso/quantidade exigida (`quotas` seguem as 6 metas) e de `records[].metas` (não vira pendência). `MonitoringCalculation.specificCare`
  traz só as contagens SIM/NÃO/N-A por pergunta (sem % geral), exposto em `/monitoring/panel` como `specificCare` (nulo sem unidade neonatal). `calculate(..., profiles: Map<setor, perfil>)`:
  no Painel com unidades dos dois perfis aparecem as perguntas dos dois (união por chave; o texto é o do primeiro perfil) e cada lançamento conta pela configuração da sua unidade.
  `MonitoringEntryData.validate` recebe a visão do perfil; resposta/"não se aplica" da 7.1 em unidade padrão → 400. **Planilha** (`MonitoringWorkbookImport`): cada linha usa o perfil da
  sua unidade (nome da unidade na planilha; linha sem unidade usa a do paciente nas outras abas); títulos extras só para neonatal em `neonatalHeaders` (Meta 02 nova, "ESCALA DE PEWS NA
  ADMISSÃO/DIÁRIA" → `mews_adm`/`mews_dia`); a aba "AVALIAÇÃO DE CUIDADOS ESPECIFIC…" (reconhecida pelo começo do nome, sem número) é a Meta 7.1: casa por registro/nome como as outras,
  usa a unidade do mesmo registro nas outras abas e, sem achar, "Paciente sem unidade; não entrou". DECISÕES: coluna neonatal numa linha de unidade padrão é ignorada (sem aviso, a
  planilha é uma só); resposta da 7.1 de unidade padrão vira aviso e não entra; o nome da unidade da planilha é quem escolhe o perfil na leitura (apelido não reconhecido cai no padrão),
  e a carga ainda descarta, com um aviso agregado, resposta de pergunta que o setor cadastrado não tem. Resto igual (ensaio, iniciais LGPD, branco não apaga, recarga com id estável).
  Exportação do mês: cada lançamento é rotulado pela configuração da sua unidade; a Meta 7.1 NÃO tem aba na exportação (pedido não pediu). Testes: `MonitoringNeonatalProfileTest`
  (domínio, sem Docker), `MonitoringNeonatalMigrationTest` (V26, Testcontainers).
  **Progresso e perfil** (08/11/2026, revisão, só testes): `MonitoringCalculations.progress` usa `fields.forSector(setor)`, mas pela regra de 03/11 (paciente gravado conclui a meta,
  respostas não importam) o perfil NÃO altera o progresso de uma configuração normal: a Meta 02 neonatal fecha no envio, no painel e na exportação do mesmo jeito que no padrão
  (os 3 primeiros testes de `MonitoringNeonatalProgressTest` só provam isso e passam mesmo sem `forSector`). A única diferença observável é meta ausente no perfil
  (`metaDone`: `meta in config.metas`); isso não acontece na prática (`revise` exige as mesmas metas e a V26 copia todas), e fica coberto por um teste com `neonatal` sem a Meta 03,
  conferido falhando ao trocar `forSector` pela configuração inteira. Meta inativa ou pergunta desativada no perfil também não muda o progresso.

- 10/11/2026 — Douglas (opção "A", migration autorizada, mesmo nível do Zezinho): quem usa o modo offline no Monitoramento. V32 só acrescenta a `monitoring_entries`
  `offline boolean NOT NULL DEFAULT false` e `device_at timestamptz NULL` (lançamentos antigos ficam false/sem horário; nada mais muda). `PUT /monitoring/entries/{id}` aceita `offline`
  (opcional; omitido = false = envio direto) e `deviceAt` (horário feito no aparelho; só vale com `offline`). Vale o ÚLTIMO envio que muda o lançamento: `SaveMonitoringEntryUseCase`
  regrava os dois (`MonitoringEntry.offline/deviceAt`, também no payload) e uma correção direta desmarca. Repetir um envio já aplicado continua no-op (não altera a marca, como o resto).
  A auditoria `CREATE/UPDATE MonitoringEntry` ganha o sufixo "(enviado pelo modo offline; feito no aparelho em …)" só quando offline; o histórico de correções (`monitoring_fixes`) não muda.
  Exclusão e importação por planilha não mexem na regra (importação grava como envio direto). `GET /monitoring/offline-usage?competence=AAAA-MM` (`GetMonitoringOfflineUsageQuery`,
  `MONITORING_PANEL_VIEW`, só leitura): por unidade e por pessoa (quem enviou por último, `updatedBy`), `offline` e `total` de lançamentos não excluídos, com totais; mesmo escopo do Painel
  (`visibleInPanel`); ordem do maior `offline` para o menor; sem nome de paciente nem lançamento individual. Resposta dos lançamentos, Painel, cálculos, Boletim e telas não mudam.
  Testes: `MonitoringEntryUseCaseTest` (marca, horário, auditoria, último envio) e `MonitoringAcceptanceTest` (colunas, contagens, permissão, escopo; dados fictícios).

- 09/11/2026 — Douglas (opção "A", "preciso que você modifique os dados de outubro"): substitui a decisão de 07/11 só para a 3A.
  3A usa `neonatal` desde **2026-10**; 3B continua desde **2026-11**; antes dessas datas, `standard`. UTI NEONATAL, UCINCO e UCINCA continuam neonatais sempre;
  demais unidades não mudam. Regra única em `MonitoringProfiles.of(nome, competência)` (`domain/MonitoringSectors.kt`), mapa `neonatalFrom`, nomes normalizados sem acento/caixa/espaços,
  comparação de texto "AAAA-MM"; frontend igual. `forSector` e todos os chamadores continuam usando a competência (envio, escolha, aprovação/publicação, lançamento, painel/exportação,
  leitura dos enviados e planilha). Na carga, `MonitoringWorkbookImport.read` usa a competência escolhida; o ensaio descobre pelas datas ou nome do arquivo e relê com ela.
  Sem competência descoberta, 3A/3B usam padrão. **Sem migration, exclusão ou regravação**: dados de outubro da 3A passam a ser lidos pelo perfil neonatal; Douglas recarrega a planilha
  de outubro da 3A para preencher o restante (branco não apaga, ids estáveis). Setembro e anteriores da 3A e outubro e anteriores da 3B conservam o perfil padrão.
  Testes fictícios: `MonitoringNeonatalProfileTest` (mesma tabela do frontend, visão/validação e planilha da 3B), `MonitoringCompetenceProfileTest`
  (ensaio da 3A de outubro por datas/nome, ensaio da carga e gravação com Meta 02 neonatal e 7.1, leitura dos enviados por competência; mantém fronteira da 3B).

- 08/11/2026 (Carregar planilha do Parto Seguro, Google Forms mensal; pedido do Douglas, opção "A"; sem migration): `POST /birth/import/{preview,check}` (ensaio) e
  `POST /birth/import` (grava), multipart `file`, mesma resposta do `/surgery/import` sem `sectors` (`months` criados/mudam/iguais/pulados por competência, `issues` linha+mensagem).
  Permissão `BIRTH_CENTRAL_VIEW` ou `MONITORING_DISTRIBUTION_MANAGE` (`BirthAccessPolicy.requireImport`); em `IdentitySecurityConfig` um matcher só para esses 3 POST, antes de
  `/birth/**`, como na Cirurgia Segura. Primeira aba (qualquer nome), cabeçalho na linha 1, dados da linha 2 (`PoiBirthWorkbookReader`). Colunas mapeadas pelo TEXTO do cabeçalho
  (sem acento/caixa/pontuação, sem "de/para/p/foi/em…" e sem o S do plural; rótulos do `BirthCatalog` + "CATEGORIAIS PROFISSIONAIS…" + "QUANTIFICAÇÃO DE PERDA SANGUÍNEA ML/IC"),
  com a LETRA (`column` do catálogo; AI=ML, AJ=IC) só de reserva: texto não reconhecido usa a posição e vira UM aviso agregado na linha 1; coluna sem alvo vira outro aviso agregado
  e não é incorporada; menos de 3 perguntas reconhecidas pelo texto recusa o arquivo ("não parece ser a do Parto Seguro"). DECISÕES: competência = mês de "DATA DO PARTO" (sem data
  válida: aviso e a linha não entra); nome só como iniciais (`PatientInitials`), o nome não é gravado nem aparece em aviso; registro só dígitos. Respostas: SIM (inclui "SIM, QUAL?",
  "SIM, TEMPO", "SIM. QUANTIDADE"; o detalhe NÃO é gravado, `details` fica vazio), NÃO; "NÃO PREENCHIDO"/"NÃO INFORMOU/INFORMADO" = NÃO com um aviso por linha listando as colunas
  (decisão do Douglas de 03/11, igual à Cirurgia Segura); célula vazia = em branco; outro texto = "Resposta não reconhecida na coluna X" e fica em branco. Risco HPP: BAIXO/MÉDIO/ALTO
  RISCO. Listas (categorias, assinaturas) separadas por vírgula fora de parênteses ("CONDUTOR (TÉCNICO DE ENFERMAGEM), ENFERMEIRA…"); "OBSTÉTRA"=OBSTETRA, "TÉCNICO DE ENFERMAGEM"=
  "TÉCNICA DE ENFERMAGEM"; item desconhecido avisa e os demais ficam. Perda sanguínea (ML 0–10000, IC 0–10) inválida avisa e fica vazia. Id estável = `P` + SHA-256(carimbo|registro|data
  do parto) (38 hex); origin = "planilha"; responsável e `userName` = quem carregou (na recarga o `userName`/`userId`/`createdAt` originais ficam). Recarga não duplica; só atualiza
  checklist de origem planilha (id igual, ou registro+data do parto+iniciais únicos); checklist de outra origem (lançado na tela, migração) nunca é sobrescrito: aviso "Checklist lançado
  na tela preservado". Mês fechado: CORREÇÃO 1 — o lançamento pela tela (`SaveBirthChecklistUseCase`) NÃO confere mês fechado (o Parto Seguro não tem período próprio), então a carga
  também não confere: removidos `BirthImportPeriodPort`/`BirthImportPeriodAdapter`; ensaio e gravação dão a mesma resposta e não tocam em setor/período (nada é criado, aberto ou travado).
  Se um dia a tela passar a conferir, a carga deve usar a mesma regra. Proteção do checklist da tela compara iniciais sem pontos/espaços/caixa (E.T.E = ETE). `PatientInitials.of("E.T.E")`
  = "ETE", e é o que a tela grava (`BirthRules.validate`), igual ao que a planilha gera. `origin`, `row`/`submittedAt` já existem em `BirthChecklist` e na persistência (sem migration). Testes: `BirthWorkbookImportTest` (dados fictícios), `ScreenAccessAcceptanceTest` (portão do assistente).

- 09/11/2026 — Douglas (opção "A", confirmada; mesma autorização do Zezinho): V29 corrige a Central da Cirurgia Segura em CC/2026-09.
  Ficam os 25 EM ANDAMENTO; exclusão física somente dos 24 COMPLETOS (como V22), com trava exata 49/24/25; qualquer divergência → RAISE NOTICE e nada apagado.
  Importadores normalizam "CENTRO CIRÚRGICO" → "CENTRO CIRURGICO" → `CC`; V11 restringe `surgery_checklists.sector` a HH/CC (não usa setor/unidade de origem).
  Regra da Central: `SurgeryStatisticsCalculator` usa `SurgeryRules.isComplete` e em andamento = total − completos; `SurgeryChecklist.complete` usa a mesma regra.
  SQL reproduz o catálogo atual: todos os quatro momentos completos, todas as perguntas aplicáveis com resposta não nula/não vazia (sem trim), inclusive info e assinaturas;
  seis condicionais só quando a mãe é exatamente SIM. NÃO/NÃO SE APLICA preenchem; conformidade e colaboradores não decidem completude.
  Lock na tabela mantém a trava estável até excluir os ids completos classificados. Outras competências, setores, tabelas e audit_logs intactos. V27/V28 não alteradas.
  Teste: `SurgeryCcSep2026MigrationTest` (Testcontainers, dados fictícios; 24+25, perguntas vazias/ausentes e condicionais, controles, 48, 23+26, 25+24, zero e reaplicação).

- 09/11/2026 — Douglas (opção "A", planilha da 3A de outubro/2026; sem migration): a leitura da importação recebe a resolução
  unidade da planilha → **nome cadastrado do setor**. A prévia usa o mesmo `SectorNameMatcher`/aliases que apresenta na escolha;
  ensaio da carga e gravação usam o mapa de setores escolhido pelo usuário. Meta 02, Meta 06 e a autorização da 7.1 usam esse nome
  e a competência, assim como o descarte final de perguntas; `ENFERMARIA 3A` resolvida para `3A` conserva as respostas neonatais em outubro.
  Fronteiras de `MonitoringProfiles.of` intactas (3A até setembro padrão; 3B até outubro padrão). Títulos extras neonatais por `SameName.key`:
  Meta 01 Parturiente/Puérpera/RN → pulseira, risco queda (genitora) → pulseira_queda, risco alergia → pulseira_alergia, placa preenchida
  corretamente → placa_identificacao; Meta 06 ESCALA ADMISSÃO MEOWS/ESCALA DIARIA MEOWS → mews_adm/mews_dia (PEWS no sistema, mesmas opções).
  GENITORA (para 3 A E 3 B) / RN (PACIENTE DA UCINCA) é nome, convertido por PatientInitials. PAPEL/PERMANENTE e A pulseira está correta
  já normalizavam corretamente. Diagnóstico da Meta 01: não há deslocamento posicional no leitor; os aliases faltantes deixam perguntas
  sem resposta e a busca antiga por prefixo genérico PULSEIRA pode capturar risco queda se a pulseira anterior não foi reconhecida.
  Os aliases explícitos corrigem essa captura. O sintoma específico SIM como tipo de pulseira não foi reproduzido com os títulos informados;
  teste XLSX com respostas distintas garante placa=SIM e tipo=PERMANENTE, sem trocar valores entre colunas.
  Meta 7.1 reconhece também FERIDA OPERATÓRIA (MÃE ACOMPANHANTE), somente se a pergunta existir na configuração; serviço social/preparo
  para alta continuam como colunas desconhecidas. TOTAL SETOR MONITORADOS em diante encerra a área de dados, mesmo sem separador vazio.
  Na importação, NÃO SE APLICA (inclui N/A/NA) em qualquer pergunta `sn` fica em branco, com um aviso por aba:
  "N respostas NÃO SE APLICA em perguntas só SIM/NÃO ficaram em branco". Tipos/configuração/validação da tela não mudam; branco continua
  sem apagar respostas existentes. Linha sem registro continua fora, agora com aviso não bloqueante para permitir carregar as demais.
  Testes fictícios: Monitoring3AWorkbookTest (inclui POI/XLSX, títulos, iniciais, resumo, opções MEOWS, N/A agregado, recarga e fronteiras),
  MonitoringCompetenceProfileTest (prévia por datas/nome, resolução ENFERMARIA 3A, ensaio e gravação com respostas neonatais e linha #ERRO),
  MonitoringImportAcceptanceTest (aviso sem registro não bloqueante e N/A agregado; contagem/persistência das demais linhas continuam exigidas).
  Validação desta alteração: `./gradlew test --offline --console=plain` passou com **680 testes, 0 falhas, 0 erros, 0 pulados**,
  incluindo integração/Testcontainers; sem alteração de contrato OpenAPI nem frontend.

## Responsável próprio da Meta 05 por unidade e mês (V37)

Exceção à regra de um colaborador por unidade: `MonitoringDistribution.hygieneResponsible` opcional no payload jsonb.
Vazio mantém o comportamento anterior. Preenchido dá ao colaborador indicado acesso apenas à higiene nessa unidade/competência;
não libera pacientes (403 inclusive na consulta com `kind=patient`), envio nem escolha do Dashboard.
O responsável da unidade mantém pacientes, envio e leitura das observações; não cria novas observações (403).
Autoria, justificativa e fechamento continuam valendo nas edições/exclusões. Gestor e administrador conservam seus acessos.
`ReadMonitoringSnapshotQuery` remove pacientes e seu histórico da visão exclusiva da higiene, com progresso só da Meta 05.
`CopyMonitoringDistributionUseCase` não copia o campo. API expõe `hygieneResponsible` e `hygieneOnly`.
V37: atribuições só em 2026-11 por IDs, setor 2C por nome normalizado e autoria transferida apenas com exatamente 10 observações ativas
do autor/setor/mês pedidos. Usuário e nome vêm de `users`; auditoria Sistema, sem reescrever histórico, aprovação ou indicadores.
Testes fictícios: `MonitoringEntryUseCaseTest`, `MonitoringDistributionHygieneTest`, `MonitoringHygieneResponsibleMigrationTest`.

## Melhorias do Douglas (01/12/2026, branch `melhorias-douglas`)

Migrações novas, só criam tabelas/permissões e não mudam dado existente: **V38** pedidos ao NSP (`ASSISTANT_REQUEST_MANAGE`, sort_order 79),
**V39** cargas do monitoramento (itens com valor anterior e apelidos de coluna por aba), **V40** cargas da planilha mensal e da lista do ano,
**V41** metas do Dashboard (`DASHBOARD_GOALS_MANAGE`, sort_order 80; grava os valores de hoje desde sempre). O ADMIN tem 80 permissões.
- Permissão nova depois do catálogo V2 entra em `addedAfterV2` de `ImportIdentityPersistenceAdapter`, senão a carga do acervo aborta.
- Teste de migração de uma versão migra até **a própria versão** (`target`), não até o fim, para não contar o que as seguintes criam.
- Controlador novo entra no `@Import` e os casos de uso dele no `@MockitoBean` de `OpenApiSnapshotTest`; rodar esse teste regrava `openapi.json`
  (depois, no frontend, `npm run api:types`).
- Desfazer carga (Cirurgia, Parto, monitoramento, planilha mensal, lista do ano): o que a carga criou é apagado, o que trocou volta ao valor anterior,
  o que alguém mexeu depois, mês fechado ou unidade aprovada fica como está; ensaio antes, tudo ou nada, uma vez só; auditoria só com contagens.
- Monitoramento: o id do paciente vem da pessoa escrita na planilha (não de quem carregou); ids antigos continuam reconhecidos.
- `GetNumberOriginQuery` (só leitura) diz por mês se o número veio do monitoramento aprovado, da planilha mensal ou de Indicadores.
- Pedidos ao NSP: chave `nsp.assistant.support-requests.enabled` (padrão true); guarda pergunta, tela e até 8 mensagens, sem anexo.
