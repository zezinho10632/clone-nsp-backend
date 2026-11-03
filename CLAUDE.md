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

## Decisões

- 03/11/2026: V19 inclui as contas Assistente (bot do grupo), colaborador com
  acesso somente à Distribuição, e Zezinho (admin), por migration autorizada
  pelo Zezinho. Sem senha em texto no código: apenas os hashes BCrypt fornecidos.
  E-mail existente conserva seus dados e id, atualizando hash, ativação e data
  de atualização; os acessos do assistente são definidos pelo e-mail.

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
  `SURGERY_CENTRAL_VIEW` ou `MONITORING_DISTRIBUTION_MANAGE` (esta é a do assistente do site). Id estável =
  `P` + SHA-256(carimbo|registro|data do procedimento); nunca grava cada carimbo duas vezes. Linha só
  reconcilia com checklist de origem `planilha` (id igual, ou setor+registro+procedimento+iniciais únicos);
  checklist de origem diferente (lançado na tela) nunca é sobrescrito. Mês fechado não entra. Nome do
  paciente só como iniciais (PatientInitials); data de nascimento não é lida. Assinaturas e responsável pela
  coleta vão para `collaborators` (V21) com o nome. Colunas numeradas são mapeadas à pergunta do catálogo por
  palavra-chave do enunciado, não por posição; coluna sem pergunta no catálogo vira aviso (linha 1) e não é
  incorporada. DECISÃO (ambígua): a pergunta 15 aparece em duas colunas; vale a primeira e a segunda gera aviso.
  Perguntas de Time out/Sign out sem enunciado reconhecível (contagens, sítio/procedimento do Time out) ficam
  como aviso até haver a planilha real para conferir os enunciados.
