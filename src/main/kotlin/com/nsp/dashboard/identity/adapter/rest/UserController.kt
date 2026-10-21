package com.nsp.dashboard.identity.adapter.rest

import com.nsp.dashboard.identity.adapter.rest.request.ChangePasswordRequest
import com.nsp.dashboard.identity.adapter.rest.request.CreateUserRequest
import com.nsp.dashboard.identity.adapter.rest.request.UpdateUserRequest
import com.nsp.dashboard.identity.adapter.rest.response.UserResponse
import com.nsp.dashboard.identity.usecase.command.ChangePasswordUseCase
import com.nsp.dashboard.identity.usecase.command.CreateUserUseCase
import com.nsp.dashboard.identity.usecase.command.DeactivateUserUseCase
import com.nsp.dashboard.identity.usecase.command.UpdateUserUseCase
import com.nsp.dashboard.identity.usecase.query.GetMyScreenAccessQuery
import com.nsp.dashboard.identity.usecase.query.GetCurrentUserQuery
import com.nsp.dashboard.identity.usecase.query.GetUserQuery
import com.nsp.dashboard.identity.usecase.query.ListUsersQuery
import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.ApiResponse
import com.nsp.dashboard.shared.web.PageParams
import com.nsp.dashboard.shared.web.PageResponse
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.data.domain.Sort
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@Tag(name = "users")
@RestController
@RequestMapping("/users")
class UserController(
    private val listUsers: ListUsersQuery,
    private val getUser: GetUserQuery,
    private val getCurrentUser: GetCurrentUserQuery,
    private val createUser: CreateUserUseCase,
    private val updateUser: UpdateUserUseCase,
    private val deactivateUser: DeactivateUserUseCase,
    private val changePassword: ChangePasswordUseCase,
    private val myScreens: GetMyScreenAccessQuery,
) {
    /** Qualquer autenticado. */
    @GetMapping("/me")
    @io.swagger.v3.oas.annotations.Operation(operationId = "userMe")
    fun me(): ApiResponse<com.nsp.dashboard.identity.adapter.rest.response.CurrentUserResponse> =
        ApiResponse.ok(IdentityRestMapper.toCurrentResponse(getCurrentUser.execute(), myScreens.execute()))

    @GetMapping
    @RequiresPermission("USER_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "userList")
    fun list(
        @RequestParam(required = false) page: Int?,
        @RequestParam(required = false) size: Int?,
    ): ApiResponse<PageResponse<UserResponse>> =
        ApiResponse.ok(PageResponse.from(listUsers.execute(PageParams.of(page, size, LIST_ORDER)), IdentityRestMapper::toResponse))

    @GetMapping("/{id}")
    @RequiresPermission("USER_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "userGet")
    fun get(@PathVariable id: UUID): ApiResponse<UserResponse> =
        ApiResponse.ok(IdentityRestMapper.toResponse(getUser.execute(id)))

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresPermission("USER_CREATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "userCreate")
    fun create(@Valid @RequestBody request: CreateUserRequest): ApiResponse<UserResponse> =
        ApiResponse.ok(
            IdentityRestMapper.toResponse(createUser.execute(IdentityRestMapper.toInput(request))),
            "Usuário criado com sucesso",
        )

    @PatchMapping("/{id}")
    @RequiresPermission("USER_UPDATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "userUpdate")
    fun update(@PathVariable id: UUID, @Valid @RequestBody request: UpdateUserRequest): ApiResponse<UserResponse> =
        ApiResponse.ok(
            IdentityRestMapper.toResponse(updateUser.execute(IdentityRestMapper.toInput(id, request))),
            "Usuário atualizado com sucesso",
        )

    /** Soft delete: marca `active=false`. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @RequiresPermission("USER_DELETE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "userDeactivate")
    fun deactivate(@PathVariable id: UUID) = deactivateUser.execute(id)

    /** Define a senha. A própria: qualquer autenticado; a de outro: `USER_UPDATE` (conferido no use case). */
    @PutMapping("/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @io.swagger.v3.oas.annotations.Operation(operationId = "userChangePassword")
    fun changePassword(@PathVariable id: UUID, @Valid @RequestBody request: ChangePasswordRequest) =
        changePassword.execute(IdentityRestMapper.toInput(id, request))

    private companion object {
        val LIST_ORDER: Sort = Sort.by("createdAt", "id")
    }
}
