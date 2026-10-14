# NSP Dashboard — backend

Kotlin 2.3, Java 21, Spring Boot 4.1.1, PostgreSQL 17. Base HTTP: `/api/v1`.

```bash
docker compose up -d postgres
./gradlew bootRun --args='--spring.profiles.active=dev'
./gradlew test --offline --console=plain
```

Na primeira execução, ou após adicionar dependências, rode
`./gradlew test --console=plain` com acesso ao Maven Central para preencher o
cache do Gradle. Depois use o comando offline acima. Isso inclui o Apache POI
usado pelo contexto `files`; `--offline` não baixa dependências ausentes.

O perfil `dev` cria `admin@nsp.local` / `nsp-dev-admin` e `gestor@nsp.local` /
`nsp-dev-gestor`, e carrega os JSON fictícios de `src/main/resources/seed-dev/`.
O seed inteiro participa de uma transação: preserva IDs, ignora lançamentos
existentes e não sobrescreve edições. Sem `dev`, não carrega seed nem essas contas.
Flyway cria o esquema em todos os perfis; Hibernate apenas valida.

Variáveis: `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`,
`SPRING_DATASOURCE_PASSWORD`, `SERVER_PORT` (8080), `NSP_JWT_SECRET`,
`NSP_ALLOWED_ORIGINS` (origens CORS separadas por vírgula). A conta inicial fora de
`dev` é configurável com `NSP_SECURITY_BOOTSTRAP_USERS_0_NAME`, `_EMAIL`, `_PASSWORD`
e `_ROLE=ADMIN`. Tokens de acesso duram 30 minutos; refresh, 7 dias, com rotação.

Swagger: `/api/v1/swagger-ui.html`; OpenAPI: `/api/v1/v3/api-docs`.
`OpenApiSnapshotTest` consulta o endpoint real por MockMvc e grava `openapi.json`
com todos os controllers, operationIds explícitos e schemas nomeados. Seus casos
de uso são mocks porque a geração do contrato não precisa do banco.
O teste de arquitetura varre os imports e nomes de tipos. Aceites usam Docker /
Testcontainers; Apache POI é a dependência adicional para leitura de `.xlsx`.

## Rotas por contexto

| Contexto | Rotas (relativas a `/api/v1`) |
|---|---|
| identity | `POST /auth/login`, `/auth/refresh`; `GET /users`, `/users/me`, `/users/{id}`; `POST /users`; `PATCH`, `DELETE /users/{id}`; `PUT /users/{id}/password`; `GET /permissions`, `/roles`, `/roles/{role}/permissions`; `PUT`, `DELETE /roles/{role}/permissions/{permissionId}` |
| organization | `GET`, `POST /sectors`, `/classifications`, `/professional-categories`; `GET`, `PATCH`, `DELETE` nos respectivos `/{id}`; `GET`, `POST /periods`; `GET`, `PATCH /periods/{id}` |
| indicators | `POST /indicators/{compliance,fall-risk,pressure-injury}` e `/{recurso}/batch`; `PATCH /indicators/{recurso}/{id}`; `GET`, `DELETE /indicators/compliance/{id}` |
| notifications | `POST /notifications/{totals,classifications,descriptions,professional-categories,self-notifications,adverse-events,growth-rates}` e `/{recurso}/batch`; `GET /notifications/totals/{id}`; `PATCH /notifications/{recurso}/{id}`; `DELETE /notifications/{totals,classifications,descriptions,professional-categories}/{id}`; `GET /notifications/growth-rates`, `/notifications/adverse-events` |
| reporting | `GET /reports/dashboard`, `/reports/notifications/{total,classification,description,professional-category,consistency-audit}`, `/reports/self-notifications`, `/reports/indicators/{compliance,fall-risk,pressure-injury}` |
| audit | `GET /audit-logs` |
| files | `POST /files/spreadsheet-import/preview`, `POST /files/spreadsheet-import` |

O catálogo de 60 permissões está em `V2__identity_permission_catalog.sql`.
ADMIN tem todas; MANAGER não tem as nove permissões administrativas. Respostas
usam `{data,message,success}`; erros incluem código, mensagem, detalhes,
requestId e timestamp. `X-Request-Id` acompanha a resposta.

## Importação mensal (contrato novo)

Ambas as rotas recebem `multipart/form-data`: `file` (`.xlsx`, até 10 MB),
`month` (1–12), `year` (2000–2100). Retornam HTTP 200. Exemplo:

```bash
curl -H "Authorization: Bearer $TOKEN" \
  -F file=@mensal.xlsx -F month=1 -F year=2030 \
  http://localhost:8080/api/v1/files/spreadsheet-import/preview
```

Preview exige `FILE_VIEW` e não grava. Retorna mês/ano, setores com IDs e grafias,
competências resolvidas, valores por bloco, campos ausentes, densidade,
grafias não reconhecidas, pendências e resumo. Setores vêm em densidade
decrescente, com desempate por nome. O resumo inclui contagens, totais de
notificações/eventos adversos, média de cada uma das oito metas e média geral das
médias disponíveis; ausências ficam `null`. As médias não tratam ausência como zero.

A gravação exige `*_CREATE` dos recursos presentes no arquivo, inclusive em
reimportações; `FILE_VIEW` é exclusivo do preview. Usa os mesmos upserts públicos
de indicadores e notificações, com uma transação para todos os blocos e auditorias.
Retorna `month`, `year`, `blocks[{block,created,updated,pending}]` e
`pending[{block,sector,field,message}]`. Os blocos são `NOTIFICATIONS`, `COMPLIANCE`,
`FALL_RISK`, `PRESSURE_INJURY`, `ADVERSE_EVENTS`. Contadores medem lançamentos
persistidos e ocorrências de pendência, não linhas da planilha.

Em NOTIFICAÇÕES, uma linha conta para o setor **notificado**, com fallback ao
notificador quando o notificado está vazio. Gera total, auto-notificação,
agrupamentos por classificação, categoria e descrição. As outras abas têm uma
linha por setor. `METAS` segue posições 1–8, intercalando admissão (5, 7) e diária
(6, 8). Riscos vão do menor ao maior; avaliação na admissão é a razão 4/5 na
queda e 7/8 na LP. Denominador zero ou `-` resulta em ausência, nunca zero.

Usa as 53 grafias do **mapa corrigido**, com fallback ao nome cadastrado. Sem setor,
competência ou referência de catálogo, devolve pendência explícita. Dados ausentes
e linhas duplicadas impedem apenas o lançamento incompleto/ambíguo; preservam o
registro anterior. Cadastros e competências precisam existir previamente.
Uma falha ao gravar qualquer bloco reverte toda a importação. Competência fechada
segue a política dos contextos donos e rejeita a operação.

Arquivo ilegível/campos obrigatórios ausentes retornam `BAD_REQUEST` 400,
`details:null`; valores inválidos retornam `VALIDATION_ERROR` 400 com
`details.fields`. Validação de arquivo e campos precede autorização; autorização
precede consultas aos cadastros. O PDF do dashboard e da série histórica continua
no frontend: não há contrato/layout de servidor observado.

## Rodar localmente com os dados reais

Depois de carregar o acervo num banco local (seção abaixo, com `--nsp.migration.dry-run=false`),
suba a API com o perfil `real`, que não aplica o seed fictício do `dev`:

```bash
./gradlew bootRun --args='--spring.profiles.active=real'
```

Os usuários migrados vêm sem senha utilizável. Para entrar, o perfil cria só o ADMIN técnico
`admin@nsp.local` / `nsp-dev-admin`, com e-mail diferente dos importados. Não ative `dev` e `real`
juntos: o `dev` grava os setores fictícios por cima.

## Migração dos dados reais

Carregar em produção é uma operação do dono do sistema. Requer Java 21, PostgreSQL 17
acessível, banco de destino separado do banco de desenvolvimento e backup antes da carga.
As migrations Flyway criam o esquema e o catálogo de permissões. Não ative `dev` ou `test`
junto com `migration`. O acervo deve ficar fora do repositório do backend e conter
`base/`, `reports/<tipo>/` e `audit-logs/todos.json`, incluindo
`base/periods-por-setor.json` (lista completa), `base/periods.json` (conferência),
`base/growth-rates.json` e os catálogos de permissões por papel.

Primeiro execute com `--nsp.migration.dry-run=true` (também é o padrão).
O dry-run faz as mesmas validações e inserções dentro de uma transação e reverte tudo.
As migrations Flyway de esquema e catálogo executadas na subida não são revertidas pelo dry-run.
Configure o banco por `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` e
`SPRING_DATASOURCE_PASSWORD`. Para efetivar:

```bash
./gradlew bootRun --args='--spring.profiles.active=migration --nsp.migration.source-dir=/caminho/externo/analise/dados --nsp.migration.dry-run=false'
```

O processo executa uma vez e encerra com código 0 quando a conciliação passa;
qualquer divergência aborta a transação e encerra com falha. Use
`--nsp.migration.report-file=/caminho/externo/conciliacao.txt` para salvar o relatório
além do log. IDs e datas conhecidos são preservados; datas desconhecidas ficam nulas.
IDs ausentes recebem UUID v5 DNS sobre tabela e chave natural. Registro detalhado com
ID comprova lançamento, mesmo zerado; `null`/lista vazia é ausência e zero agregado sem
ID é ignorado por não ser distinguível. Os dois campos de admissão de conformidade
ficam nulos. URLs de imagens do original são descartadas.

As senhas não estão no acervo: os usuários importados recebem um hash inutilizável.
Após a carga, configure um **ADMIN novo**, com e-mail diferente dos importados, em
`nsp.security.bootstrap-users` e suba a API sem o perfil `migration`. Esse ADMIN deve
redefinir as senhas pela API. O bootstrap só cria contas ausentes; não redefine contas
existentes. O carregador não cria bootstrap durante a migração. A auditoria preserva
os snapshots originais e acrescenta uma entrada `LOG/Migration` com executor técnico
(UUID zero); reexecução idêntica não acrescenta outra entrada.
