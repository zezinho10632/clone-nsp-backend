# Iniciais de paciente — 03/11/2026

A API converte nomes de pacientes ao salvar monitoramento (PUT de tela/tablet/fila offline e importação), Cirurgia e Parto, inclusive a carga histórica por arquivo. O frontend converte leitura, envio, histórico e prévia de correção, fila e cópias offline antigas. Relatórios e exportações usam os mesmos dados convertidos; não houve alteração de contrato HTTP.

## Inventário de persistência (código e migrations V5–V19; auditoria V4)

A V20 altera exclusivamente estes seis campos:

| Tabela | Campo | Escopo |
| --- | --- | --- |
| monitoring_entries | payload.data.name | data.kind = patient, inclusive excluídos |
| monitoring_fixes | payload.patient | rótulo vinculado a lançamento kind = patient; preserva higiene |
| monitoring_fixes | payload.before | field = name |
| monitoring_fixes | payload.after | field = name |
| surgery_checklists | initials | planilha e sistema |
| birth_checklists | initials | planilha e sistema |

Demais campos verificados:

- `monitoring_entries.payload.createdBy.name` / `updatedBy.name`, `monitoring_fixes.payload.userName`, distribuições (`responsible.name`, `sent.byName`, `approved.byName`) e versões de campos (`updatedBy.name`): colaboradores/autores, preservados.
- Cirurgia e Parto: `created_by_name`, `updated_by_name` e Parto `responsible`: nomes de colaboradores, preservados. Cirurgia `answers.nome` e Parto `answers.nome_ig` são respostas SIM/NÃO de conferência, não nomes. Outros `answers`, `details`, `multi` e datas inválidas não possuem campo de nome de paciente.
- Notificações (V6): totais, classificações, descrições e categorias profissionais; nenhum campo de paciente. Indicadores (V5): percentuais/riscos agregados, sem nomes.
- Raio-X (V9): `scope`, `months`, `not_loaded`, `units`, `metrics`, `panorama`, `priorities`, `narrative` e achados `evidence` são análises de indicadores agregados; não recebem fichas ou nomes de paciente. `user_name`, `narrative_by`, `updated_by` e eventos identificam profissionais, preservados.
- `audit_logs` (V4 e ações acrescentadas em V8–V16): monitoramento registra IDs e ações; Cirurgia/Parto registram setor, datas e preenchimento; import/export registram arquivo, autor e contagens. Não grava campo estruturado de nome de paciente. A carga do acervo copia `details` como texto livre; sem ler dados reais não é possível garantir o conteúdo desses textos ou adivinhar nomes com segurança. A V20 não os modifica. `user_name` permanece inteiro e a trilha imutável não é alterada.
- V7/V10/V12/V13/V15/V16/V18/V19: datas, acessos, ações de auditoria e aliases de setores, sem novo nome de paciente. V17 `assistant_embeddings`: hash/vetor do manual, sem nomes de paciente. Chat não persiste conversas; contexto e ferramentas usam agregados e a prévia de importação já convertida.

A regra trata campos de identificação; texto livre de observação/justificativa/chat não é analisado para tentar adivinhar nomes. Não houve leitura de dados reais.

## Regra e idempotência

Kotlin `shared/domain/PatientInitials.kt`, TypeScript `monitoring/domain/patientInitials.ts` e SQL `patient_initials(text)` usam decomposição Unicode, removem acentos, extraem partes alfabéticas e ignoram de/da/do/das/dos/e em qualquer caixa. Vazio permanece vazio, SQL NULL permanece NULL.

Ambiguidade explicitada: bloco único em maiúsculas é considerado iniciais já informadas, mesmo quando poderia ser nome isolado ou coincidir com partícula (DE). Iniciais pontuadas também são preservadas, inclusive D.E. → DE. Isso permite idempotência sem lista de nomes. Uma palavra isolada em minúsculas é abreviada. Convenção informada ao usuário durante o trabalho.

A importação normaliza antes de agrupar/comparar entre abas. Registro continua sendo a chave estável de união e do UUID determinístico (com competência/unidade/autor); comparar conteúdo usa nome já convertido. Recarregar planilha com nome completo ou com as mesmas iniciais não duplica fichas.

## Migration e diagnóstico

`V20__patient_initials.sql` contém função SQL sem extensões/lista de nomes; preserva IDs, quantidades, autoria e horários. Só atualiza valores que mudariam, sendo reaplicável. `scripts/contar-iniciais-paciente.sql` é somente leitura, independente da V20, conta os seis campos e nunca imprime nomes.

Teste de migration inclui registros fictícios nos quatro destinos, ficha excluída, higiene, autor/responsável e auditoria; verifica conversão, reaplicação e equivalência SQL/Kotlin. Front testa regra, mapeamento, tabela/histórico, fila e cache antigos. Expectativas antigas de nomes completos/pontos foram ajustadas explicitamente à LGPD, sem remover verificações.

## Validação

- Frontend: `npm run lint` (zero erros, oito avisos preexistentes), `npm run test -- --maxWorkers=2` (121 arquivos, 602 testes) e `npm run build` (inclui `vue-tsc --noEmit`) passaram.
- PostgreSQL 16 temporário local: migrations V1–V19 + fixtures fictícias + contador antes da V20 (1 por campo) + V20 + contador depois (0 nos seis campos), sem dados de produção.
- Backend: `./gradlew test --offline --console=plain` passou: 535 testes, zero falhas/erros/ignorados, incluindo Testcontainers/PostgreSQL 17 e reaplicação da V20. O teste adicional `PatientInitialsSourceTest` também passou (1 teste), executado com `--tests '*PatientInitialsSourceTest' -Pkotlin.compiler.execution.strategy=in-process`, após sua inclusão.
- `git diff --check`: passou nos dois repositórios. Contrato HTTP inalterado, sem regeneração necessária de tipos.
