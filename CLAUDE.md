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

- 03/11/2026 (LGPD): nomes de pacientes são gravados/exibidos apenas como iniciais,
  por PatientInitials (também importação e PUT offline). Remove acentos, ignora
  de/da/do/das/dos/e e pontuação; bloco único em maiúsculas e iniciais pontuadas
  são preservados para idempotência. Um bloco maiúsculo isolado é ambíguo e é
  considerado iniciais, inclusive DE. Autores, profissionais e responsáveis mantêm
  o nome inteiro. V20 converte o legado e o histórico de correções.
