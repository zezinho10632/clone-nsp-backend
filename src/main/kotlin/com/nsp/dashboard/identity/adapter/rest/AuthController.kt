package com.nsp.dashboard.identity.adapter.rest

import com.nsp.dashboard.identity.adapter.rest.request.LoginRequest
import com.nsp.dashboard.identity.adapter.rest.request.RefreshTokenRequest
import com.nsp.dashboard.identity.adapter.rest.response.LoginResponse
import com.nsp.dashboard.identity.adapter.rest.response.TokenRefreshResponse
import com.nsp.dashboard.identity.usecase.command.AuthenticateUserUseCase
import com.nsp.dashboard.identity.usecase.command.RefreshTokenUseCase
import com.nsp.dashboard.shared.web.ApiResponse
import io.swagger.v3.oas.annotations.security.SecurityRequirements
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Tag(name = "auth")
@SecurityRequirements // rotas públicas: sem token
@RestController
@RequestMapping("/auth")
class AuthController(
    private val authenticateUser: AuthenticateUserUseCase,
    private val refreshToken: RefreshTokenUseCase,
) {
    @PostMapping("/login")
    @io.swagger.v3.oas.annotations.Operation(operationId = "authLogin")
    fun login(@Valid @RequestBody request: LoginRequest): ApiResponse<LoginResponse> =
        ApiResponse.ok(IdentityRestMapper.toResponse(authenticateUser.execute(IdentityRestMapper.toInput(request))))

    @PostMapping("/refresh")
    @io.swagger.v3.oas.annotations.Operation(operationId = "authRefresh")
    fun refresh(@Valid @RequestBody request: RefreshTokenRequest): ApiResponse<TokenRefreshResponse> =
        ApiResponse.ok(IdentityRestMapper.toResponse(refreshToken.execute(IdentityRestMapper.toInput(request))))
}
