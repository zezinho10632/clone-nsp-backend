package com.nsp.dashboard.identity.adapter.rest

import com.nsp.dashboard.identity.adapter.rest.response.PermissionResponse
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.command.GrantRolePermissionUseCase
import com.nsp.dashboard.identity.usecase.command.RevokeRolePermissionUseCase
import com.nsp.dashboard.identity.usecase.query.ListRolePermissionsQuery
import com.nsp.dashboard.identity.usecase.query.ListRolesQuery
import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.ApiResponse
import com.nsp.dashboard.shared.web.PageParams
import com.nsp.dashboard.shared.web.PageResponse
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/**
 * Papéis e as permissões de cada um. Concessão e revogação são **por item**
 * (`PUT`/`DELETE` em `/roles/{role}/permissions/{permissionId}`); a coleção só
 * aceita `GET`.
 */
@Tag(name = "roles")
@RestController
@RequestMapping("/roles")
class RoleController(
    private val listRoles: ListRolesQuery,
    private val listRolePermissions: ListRolePermissionsQuery,
    private val grantRolePermission: GrantRolePermissionUseCase,
    private val revokeRolePermission: RevokeRolePermissionUseCase,
) {
    /** Lista de nomes de papel, paginada — `content: ["ADMIN", "MANAGER"]`. */
    @GetMapping
    @RequiresPermission("ROLE_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "roleList")
    fun list(
        @RequestParam(required = false) page: Int?,
        @RequestParam(required = false) size: Int?,
    ): ApiResponse<PageResponse<Role>> =
        ApiResponse.ok(PageResponse.from(listRoles.execute(PageParams.of(page, size))) { it })

    /** Lista simples (sem paginação), na ordem do catálogo. */
    @GetMapping("/{role}/permissions")
    @RequiresPermission("ROLE_PERMISSION_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "rolePermissions")
    fun permissions(@PathVariable role: Role): ApiResponse<List<PermissionResponse>> =
        ApiResponse.ok(listRolePermissions.execute(role).map(IdentityRestMapper::toResponse))

    @PutMapping("/{role}/permissions/{permissionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @RequiresPermission("ROLE_PERMISSION_UPDATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "roleGrant")
    fun grant(@PathVariable role: Role, @PathVariable permissionId: UUID) =
        grantRolePermission.execute(role, permissionId)

    @DeleteMapping("/{role}/permissions/{permissionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @RequiresPermission("ROLE_PERMISSION_DELETE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "roleRevoke")
    fun revoke(@PathVariable role: Role, @PathVariable permissionId: UUID) =
        revokeRolePermission.execute(role, permissionId)
}
