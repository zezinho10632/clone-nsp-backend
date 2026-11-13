package com.nsp.dashboard.identity.adapter.rest

import com.nsp.dashboard.identity.adapter.rest.response.SessionResponse
import com.nsp.dashboard.identity.usecase.command.RevokeOtherOwnSessionsUseCase
import com.nsp.dashboard.identity.usecase.command.RevokeOwnSessionUseCase
import com.nsp.dashboard.identity.usecase.command.RevokeSessionUseCase
import com.nsp.dashboard.identity.usecase.command.RevokeUserSessionsUseCase
import com.nsp.dashboard.identity.usecase.query.ListMySessionsQuery
import com.nsp.dashboard.identity.usecase.query.ListSessionsQuery
import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.ApiResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/**
 * Dispositivos conectados: as sessões (login num aparelho) da própria pessoa e, para quem gere usuários, as de todos.
 * O "Sair" do próprio aparelho fica em `POST /auth/logout`.
 */
@Tag(name = "sessions")
@RestController
class SessionController(
    private val listMySessions: ListMySessionsQuery,
    private val revokeOwnSession: RevokeOwnSessionUseCase,
    private val revokeOtherOwnSessions: RevokeOtherOwnSessionsUseCase,
    private val listSessions: ListSessionsQuery,
    private val revokeSession: RevokeSessionUseCase,
    private val revokeUserSessions: RevokeUserSessionsUseCase,
) {
    /** Qualquer autenticado. */
    @GetMapping("/users/me/sessions")
    @Operation(operationId = "sessionListMine")
    fun mine(): ApiResponse<List<SessionResponse>> =
        ApiResponse.ok(listMySessions.execute().map(IdentityRestMapper::toResponse))

    /** Encerra uma sessão da própria pessoa. Qualquer autenticado. */
    @DeleteMapping("/users/me/sessions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "sessionRevokeMine")
    fun revokeMine(@PathVariable id: UUID) = revokeOwnSession.execute(id)

    /** "Sair dos outros aparelhos": mantém só a sessão deste aparelho. Qualquer autenticado. */
    @DeleteMapping("/users/me/sessions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "sessionRevokeMyOthers")
    fun revokeMyOthers() {
        revokeOtherOwnSessions.execute()
    }

    @GetMapping("/sessions")
    @RequiresPermission("USER_UPDATE")
    @Operation(operationId = "sessionList")
    fun list(@RequestParam(required = false) userId: UUID?): ApiResponse<List<SessionResponse>> =
        ApiResponse.ok(listSessions.execute(userId).map(IdentityRestMapper::toResponse))

    @DeleteMapping("/sessions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @RequiresPermission("USER_UPDATE")
    @Operation(operationId = "sessionRevoke")
    fun revoke(@PathVariable id: UUID) = revokeSession.execute(id)

    /** Tira a conta de todos os aparelhos, sem trocar a senha. */
    @DeleteMapping("/users/{id}/sessions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @RequiresPermission("USER_UPDATE")
    @Operation(operationId = "sessionRevokeAllOfUser")
    fun revokeAllOfUser(@PathVariable id: UUID) {
        revokeUserSessions.execute(id)
    }
}
