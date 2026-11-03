# Iniciais de paciente — 03/11/2026

A API converte nomes de pacientes ao salvar monitoramento (PUT de tela/tablet/fila offline e importação), Cirurgia e Parto, inclusive a carga histórica por arquivo. O frontend converte entrada nova e prévia de correção; preserva as iniciais devolvidas pela API no histórico e na exibição. Fila e cópias offline antigas recebem conversão versionada uma vez. Relatórios e exportações usam os mesmos dados convertidos; não houve alteração de contrato HTTP.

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

## Regra — correção da rodada 2

Kotlin `shared/domain/PatientInitials.kt`, TypeScript `monitoring/domain/patientInitials.ts`, SQL `patient_initials(text)` e o contador usam decomposição Unicode, removem acentos, extraem partes alfabéticas e ignoram de/da/do/das/dos/e em qualquer caixa. Cada parte dá sua primeira letra, inclusive palavras maiúsculas: MARIA → M, MR bruto → M; M.R. e M R → MR. Vazio permanece vazio e SQL NULL permanece NULL. Iniciais explicitamente pontuadas conservam também a letra E (D.E. → DE; E. → E); E isolado sem ponto é partícula. A heurística de bloco maiúsculo foi removida.

A transformação bruta não é idempotente sobre iniciais concatenadas. Conforme a decisão explícita da rodada 2, o PUT/edição preserva o nome enviado igual ao persistido; isso vale para Monitoramento, Cirurgia e Parto. Importação normaliza uma única vez na leitura das células, preserva o resultado ao finalizar a ficha e agrupa/compara entre abas e compara com as iniciais persistidas, usando registro na identidade estável da ficha. Recarregar a mesma planilha completa não duplica fichas nem gera alterações.

O frontend converte apenas nome novo/alterado. As respostas da API são a autoridade e já contêm iniciais; reconvertê-las encurtaria JSS. Ao enviar iniciais convertidas, usa pontos entre as letras (J.S.S), que o backend interpreta pela regra normal. Fila e cache marcam a versão da conversão para evitar abreviar novamente ao reabrir. Cache antigo tolera ausência de `fixes` e `patient`; identifica higiene pelo `kind` do lançamento vinculado, sem depender de rótulo. O mapper recebe o histórico já convertido da API e preserva o rótulo.

## Migration e diagnóstico

`V20__patient_initials.sql` transforma os seis campos do inventário acima uma única vez pelo Flyway, sem lista de nomes, preservando IDs, quantidade, autoria e horários. Não reaplicar manualmente seu SQL: isso encurtaria iniciais concatenadas. O teste reaplica o **Flyway** e comprova que a V20 não roda outra vez.

`scripts/contar-iniciais-paciente.sql` é somente leitura, independente da V20, conta os seis campos sem imprimir nomes. Mede a transformação bruta: após V20 pode contar iniciais concatenadas que mudariam numa nova transformação. Não é um detector de nomes completos, nem uma indicação para reaplicar a migration. Dados legados concatenados também são abreviados na primeira V20, como determinado na rodada 2.

Testes só com dados fictícios: regra incluindo palavra única maiúscula; preservação em reedição; importação real da mesma planilha duas vezes; migration com os quatro destinos, ficha excluída, higiene, autor/responsável, auditoria e equivalência SQL/Kotlin; frontend com tabela, histórico, envio pontuado, reabertura da fila/cache e formatos antigos incompletos.

## Validação da rodada 2

- Frontend: `npm run lint` sem erros (oito avisos preexistentes); `npm run test -- --maxWorkers=2`: 121 arquivos e 608 testes passaram; `npm run build`, incluindo `vue-tsc --noEmit`, passou.
- Backend: `./gradlew test --offline --console=plain` passou: 539 testes, zero falhas/erros/ignorados, incluindo Testcontainers/PostgreSQL 17, V20 e importação repetida. Depois, `./gradlew test --offline --console=plain --tests '*MonitoringImportTest'` passou com cinco testes, incluindo a regressão adicional (nome vazio, inicial E, palavra maiúscula e conversão única) acrescentada após a compilação da bateria completa.
- Contrato HTTP inalterado; nenhum tipo gerado precisou de ajuste.
- `git diff --check` passou nos dois repositórios.
