package com.nsp.dashboard.identity.adapter.rest

import com.nsp.dashboard.identity.adapter.rest.request.*
import com.nsp.dashboard.identity.adapter.rest.response.*
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.command.SetRoleScreenAccessUseCase
import com.nsp.dashboard.identity.usecase.command.SetUserScreenAccessUseCase
import com.nsp.dashboard.identity.usecase.query.*
import com.nsp.dashboard.shared.web.ApiResponse
import io.swagger.v3.oas.annotations.Operation
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/access")
class ScreenAccessController(private val catalog: ListAccessScreensQuery, private val roles: GetRoleScreenAccessQuery,
    private val users: GetUserScreenAccessQuery, private val me: GetMyScreenAccessQuery,
    private val setRole: SetRoleScreenAccessUseCase, private val setUser: SetUserScreenAccessUseCase) {
    @GetMapping("/screens") @Operation(operationId = "accessScreens")
    @PreAuthorize("principal.role.name() == 'ADMIN'")
    fun screens(): ApiResponse<List<ScreenResponse>> = ApiResponse.ok(catalog.execute().map(ScreenAccessMapper::toResponse))

    @GetMapping("/roles") @Operation(operationId = "accessRoles")
    @PreAuthorize("principal.role.name() == 'ADMIN'")
    fun roles(): ApiResponse<List<RoleScreenAccessResponse>> = ApiResponse.ok(roles.execute().map(ScreenAccessMapper::toResponse))

    @GetMapping("/users/{userId}") @Operation(operationId = "accessUser")
    @PreAuthorize("principal.role.name() == 'ADMIN'")
    fun user(@PathVariable userId: UUID): ApiResponse<List<UserScreenAccessResponse>> =
        ApiResponse.ok(users.execute(userId).map(ScreenAccessMapper::toResponse))

    @GetMapping("/me") @Operation(operationId = "accessMe")
    fun me(): ApiResponse<MyScreenAccessResponse> = ApiResponse.ok(MyScreenAccessResponse(me.execute()))

    @PutMapping("/roles/{role}/screens/{screen}") @Operation(operationId = "accessSetRole")
    @PreAuthorize("principal.role.name() == 'ADMIN'")
    fun setRole(@PathVariable role: Role, @PathVariable screen: String, @RequestBody request: SetRoleScreenAccessRequest): ApiResponse<Unit> {
        setRole.execute(role, screen, request.allowed)
        return ApiResponse.ok(Unit, "Acesso do cargo atualizado")
    }

    @PutMapping("/users/{userId}/screens/{screen}") @Operation(operationId = "accessSetUser")
    @PreAuthorize("principal.role.name() == 'ADMIN'")
    fun setUser(@PathVariable userId: UUID, @PathVariable screen: String, @RequestBody request: SetUserScreenAccessRequest): ApiResponse<Unit> {
        setUser.execute(userId, screen, request.allowed)
        return ApiResponse.ok(Unit, "Acesso da pessoa atualizado")
    }
}
