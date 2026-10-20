# Implementação do contexto monitoring

Especificação: `../CLAUDE (2).md`, aprovada em 17/10/2026. Nenhum commit foi feito. V1–V7 não foram alteradas.

## Entrega

O contexto `com.nsp.dashboard.monitoring` contém domínio puro, comandos por ação, consultas por pergunta, política de acesso, porta de persistência, adaptadores JDBC/REST, contratos próprios e configuração Spring. A migração V8 cria as tabelas, o papel, as permissões e as 38 perguntas padrão. As revisões do formulário são preservadas em `monitoring_field_versions`; cada lançamento registra a versão usada no salvamento.

Distribuição, envio, correções, indicadores e auditoria usam transações. Escritas de uma unidade, fechamento e importações compartilham o lock do `Period`. Um lock transacional adicional por UUID protege a criação concorrente do mesmo lançamento, inclusive entre unidades diferentes. Repetir um PUT sem mudanças preserva identidade, horários e histórico. Lançamentos excluídos não podem ser recriados por um PUT atrasado.

O histórico tem uma linha por campo alterado, incluindo dados do paciente, datas, respostas, não aplicabilidade, observações de higiene e exclusão lógica. Os nomes das perguntas são preservados no histórico. Autoria inclui id, nome e e-mail; os horários são UTC e preenchidos pelo servidor.

O envio e toda escrita posterior ao envio materializam Conformidade, Risco de queda e Risco de LP pela API pública `WriteMonitoringIndicatorsUseCase`, sem acesso às entidades internas de indicators. Valores sem dado ficam nulos, inclusive quando uma exclusão ou correção remove o último válido. A origem `MONITORING` permanece protegida mesmo se todos os lançamentos forem excluídos.

R15 é aplicada no upsert usado pela importação de planilhas e pelas rotas de lote. A unidade/competência enviada preserva os três indicadores. O lote retorna `MONITORING_PRESERVED`; a importação XLSX informa a preservação em `pending[]`, com `field = source`. O catálogo da migração histórica continua validando exatamente as permissões legadas, preservando as permissões acrescentadas em V8.

## Rotas

Base: `/api/v1`. Sucesso usa `ApiResponse<T>`. Escritas retornam mensagem em português.

| Método | Rota | Contrato principal |
|---|---|---|
| GET | `/monitoring/me?competence=AAAA-MM` | Unidades acessíveis, responsável, progresso, envio, fechamento, alterações e resultado |
| GET | `/monitoring/entries?competence=&sectorId=` | Unidade, quotas, envio, fechamento, responsável, usuários, lançamentos, histórico e progresso |
| PUT | `/monitoring/entries/{uuid}` | Paciente ou higiene; `reason` opcional conforme regra; autoria e horários do servidor |
| DELETE | `/monitoring/entries/{uuid}?reason=` | Exclusão lógica idempotente |
| POST | `/monitoring/send` | `{ competence, sectorId }`; aceita abaixo da quota e permite reenvio |
| GET | `/monitoring/panel?competence=&sectorId=` | Metas, resultado, higiene, riscos, unidades, registros e histórico |
| GET | `/monitoring/fields` | Versão, perguntas, autoria e horário da configuração |
| PUT | `/monitoring/fields` | `{ version, metas }`; retorna configuração e `changes[]` |
| GET | `/monitoring/distribution?competence=` | Distribuição do mês |
| PUT | `/monitoring/distribution` | `{ competence, sectorId, collaboratorId, quotas?, extra?, replaceExisting? }` |
| DELETE | `/monitoring/distribution?competence=&sectorId=` | Remove distribuição ainda sem lançamentos/histórico/envio |
| POST | `/monitoring/distribution/copy` | `{ competence }`; copia o mês imediatamente anterior |

As chaves das metas são `01`, `02`, `03`, `05`, `06`, `07`. Na configuração e nos pacientes, `05` não é configurável e não entra em `answers`. As categorias, os momentos e as respostas usam os valores literais da especificação. Nova pergunta pode enviar `key: ""`; a chave definitiva é gerada pelo servidor. Chaves existentes devem ser preservadas. Há conflito 409 ao salvar uma versão desatualizada da configuração.

Erros: 400 para entrada/configuração inválida; 403 para permissão/escopo/autoria; 409 para distribuição ocupada, mudança de unidade/competência/tipo, tentativa de recriar excluído e configuração desatualizada; 422 para justificativa obrigatória ausente ou inválida; 423 para competência fechada nas escritas de monitoramento de não administradores.

## Permissões

| Permissão | ADMIN | MANAGER | COLLABORATOR |
|---|---|---|---|
| MONITORING_DISTRIBUTION_MANAGE | sim | não | não |
| MONITORING_ENTRY_CREATE | sim | sim | sim |
| MONITORING_ENTRY_UPDATE | sim | sim | sim |
| MONITORING_ENTRY_DELETE | sim | sim | sim |
| MONITORING_SEND | sim | não | sim |
| MONITORING_PANEL_VIEW | sim | sim | não |
| MONITORING_FIELDS_MANAGE | sim | sim | não |

O catálogo passa a ter 67 permissões: ADMIN 67, MANAGER 56 e COLLABORATOR 4. O rótulo do novo papel é “Colaborador de monitoramento”. O enum REST continua serializado pelo nome técnico.

O colaborador acessa somente unidades atribuídas ou com acesso extra no mês e altera/exclui apenas lançamentos próprios. Acesso extra permite ler os demais lançamentos e criar os próprios. Recebe 403 nos demais contextos e no painel, além de não poder distribuir nem configurar perguntas. Autenticação e endpoints públicos já existentes continuam disponíveis. As restrições de papel são garantidas mesmo diante de concessão manual indevida de uma permissão: gestor não envia e colaborador não acessa o painel.

## Decisões e suposições

- As datas do paciente são opcionais, conforme a regra explícita de 4.1; nome e registro são obrigatórios. Uma observação de higiene pode ser salva incompleta para sincronização; o progresso exige categoria, turno, adorno, técnica e ao menos um momento.
- Configuração vigente vale imediatamente nas leituras e nas próximas contas. Respostas antigas não são reescritas; uma resposta já salva continua aceita em uma correção de outro campo mesmo após mudança do tipo da pergunta. Mudar configuração, isoladamente, não republica indicadores enviados.
- Todos os gestores com `MONITORING_FIELDS_MANAGE` configuram perguntas. Fichas de transição continuam entrando no percentual. O gestor corrige diretamente; não foi criado fluxo de devolução.
- Datas, troca de leito e demais campos seguem o último salvamento, com histórico. Dois UUIDs diferentes continuam representando dois lançamentos: não há deduplicação por registro de paciente, conforme os itens em aberto.
- Distribuir prepara o `Period` se necessário. Quotas padrão são 15 e 20 na Meta 05; cada PUT de distribuição atualiza uma unidade. Quotas rejeitam decimais e texto, em vez de truncar ou converter valores.
- A troca de responsável exige `replaceExisting=true`; sem isso, outro colaborador provoca 409. A troca conserva o envio e os lançamentos. Remover uma distribuição com histórico, lançamentos ou envio resulta em 409 para preservar acesso aos registros.
- R15 protege a unidade/competência inteira, incluindo valores ausentes, desde o primeiro envio. Não existe remoção automática dessa proteção.
- Percentuais são calculados com precisão integral e arredondados apenas no resultado final de cada métrica. A média da meta usa os percentuais não arredondados das perguntas com válidos. O agregado do painel usa todas as observações das unidades selecionadas.
- Um PUT ou DELETE que já foi aplicado não exige uma nova justificativa para repetir a mesma operação sem alterações. O bloqueio de competência e a autorização continuam sendo verificados.
- A API não conhece a fila local do tablet. O frontend deve impedir o envio enquanto houver operações locais pendentes; o servidor calcula sobre os registros já sincronizados.
- Não foi alterado o frontend nem executado `npm run api:types`; o OpenAPI do backend é o artefato para essa geração.

## Verificação

- Compilação principal e dos testes: passou pelo Gradle com Kotlin 2.3.21/JVM 21 e os plugins Spring/JPA.
- **`./gradlew test --console=plain`: BUILD SUCCESSFUL, 361 testes executados, 0 falhas, 0 erros, 0 ignorados.** Inclui todas as integrações com PostgreSQL/Testcontainers e o snapshot OpenAPI. A asserção legada que esperava somente dois papéis foi atualizada para ADMIN, MANAGER e COLLABORATOR.
- Os 12 cenários de `MonitoringAcceptanceTest` passaram com PostgreSQL/Testcontainers. Cobrem PUT repetido e concorrente, escopo e acesso extra, envio abaixo da quota, materialização e recálculo, gestor, fechamento, exclusão lógica, histórico por campo, datas, higiene, conflitos, campos versionados, cópia e rollback de correção quando a auditoria falha.
- O novo cenário de `FilesAcceptanceTest` passou com uma planilha XLSX real: METAS e riscos preservam o mês enviado e informam a origem mantida. As demais integrações existentes também passaram.
- `OpenApiSnapshotTest` passou pelo Gradle e regenerou `openapi.json`: 8 paths e 12 operações de monitoramento, esquemas nomeados, os oito campos oficiais de conformidade e o enum COLLABORATOR.
- `git diff --check`: passou.
- Como verificação adicional durante os bloqueios iniciais do sandbox, todo o código também foi compilado diretamente e 208 testes sem banco, mais o snapshot OpenAPI, passaram via JUnit Launcher com as dependências do cache. A execução normal posterior do Gradle conseguiu usar Docker/Testcontainers.

Pendências de implementação e de verificação do backend neste escopo: nenhuma.

## Arquivos criados
- `src/main/kotlin/com/nsp/dashboard/monitoring/adapter/persistence/MonitoringPersistenceAdapter.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/adapter/rest/MonitoringController.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/adapter/rest/MonitoringExceptionHandler.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/adapter/rest/MonitoringMapper.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/adapter/rest/request/MonitoringQuotaDeserializer.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/adapter/rest/request/MonitoringRequests.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/adapter/rest/response/MonitoringResponses.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/config/MonitoringConfig.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/domain/MonitoringCalculations.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/domain/MonitoringFields.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/domain/MonitoringMetas.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/domain/MonitoringModels.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/usecase/authorization/MonitoringAccessPolicy.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/usecase/command/CopyMonitoringDistributionUseCase.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/usecase/command/DeleteMonitoringDistributionUseCase.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/usecase/command/DeleteMonitoringEntryUseCase.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/usecase/command/PublishMonitoringIndicatorsUseCase.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/usecase/command/SaveMonitoringDistributionUseCase.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/usecase/command/SaveMonitoringEntryUseCase.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/usecase/command/SaveMonitoringFieldsUseCase.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/usecase/command/SendMonitoringUnitUseCase.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/usecase/port/MonitoringRepositoryPort.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/usecase/query/GetMonitoringDistributionQuery.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/usecase/query/GetMonitoringEntriesQuery.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/usecase/query/GetMonitoringFieldsQuery.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/usecase/query/GetMonitoringPanelQuery.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/usecase/query/GetMyMonitoringQuery.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/usecase/query/MonitoringReadModels.kt`
- `src/main/kotlin/com/nsp/dashboard/monitoring/usecase/query/ReadMonitoringSnapshotQuery.kt`
- `src/test/kotlin/com/nsp/dashboard/monitoring/MonitoringFixtures.kt`
- `src/test/kotlin/com/nsp/dashboard/monitoring/adapter/rest/MonitoringAcceptanceTest.kt`
- `src/test/kotlin/com/nsp/dashboard/monitoring/adapter/rest/MonitoringRestContractTest.kt`
- `src/test/kotlin/com/nsp/dashboard/monitoring/domain/MonitoringDomainTest.kt`
- `src/test/kotlin/com/nsp/dashboard/monitoring/domain/MonitoringFieldsTest.kt`
- `src/test/kotlin/com/nsp/dashboard/monitoring/usecase/MonitoringEntryUseCaseTest.kt`
- `src/test/kotlin/com/nsp/dashboard/monitoring/usecase/MonitoringIndicatorsUseCaseTest.kt`
- `src/main/kotlin/com/nsp/dashboard/identity/usecase/query/GetUserReferenceQuery.kt`
- `src/main/kotlin/com/nsp/dashboard/indicators/usecase/command/WriteMonitoringIndicatorsUseCase.kt`
- `src/main/resources/db/migration/V8__monitoring_schema_and_permissions.sql`
- `docs/monitoring-implementacao.md`

Arquivos existentes ajustados: segurança e papel de identity; verificação da migração histórica; porta/adaptador e upsert de indicators; importação XLSX em files; testes de permissões, indicadores e importação; `OpenApiSnapshotTest.kt`; `openapi.json`.
