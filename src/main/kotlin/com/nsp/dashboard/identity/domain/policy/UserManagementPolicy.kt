package com.nsp.dashboard.identity.domain.policy

import com.nsp.dashboard.identity.domain.Role

/**
 * Impede escalada de privilégio pela gestão de usuários.
 *
 * O MANAGER tem `USER_UPDATE` mas não tem `USER_CREATE` nem `USER_DELETE`. Sem
 * esta regra, `USER_UPDATE` bastaria para ele se promover a ADMIN, ou trocar a
 * senha de um ADMIN e assumir a conta — contornando as 9 permissões que
 * separam os papéis.
 *
 * ⚠️ Regra **nossa**, apoiada na decisão D5 do `BRIEFING-CONSTRUCAO.md` §5
 * ("não teremos bug"): o comportamento do serviço analisado nesses casos não
 * foi observado, porque testá-lo exigiria alterar contas reais.
 */
object UserManagementPolicy {

    /** Só ADMIN altera papel — de qualquer usuário, inclusive o próprio. */
    fun canChangeRole(actorRole: Role): Boolean = actorRole == Role.ADMIN

    /** Só ADMIN ativa ou desativa conta por edição. */
    fun canChangeActive(actorRole: Role): Boolean = actorRole == Role.ADMIN

    /** A conta de um ADMIN só é editada, ou tem a senha definida, por um ADMIN. */
    fun canManage(actorRole: Role, targetRole: Role): Boolean =
        actorRole == Role.ADMIN || targetRole != Role.ADMIN
}
