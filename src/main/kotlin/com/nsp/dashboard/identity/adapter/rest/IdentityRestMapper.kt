package com.nsp.dashboard.identity.adapter.rest

import com.nsp.dashboard.identity.adapter.rest.request.ChangePasswordRequest
import com.nsp.dashboard.identity.adapter.rest.request.CreateUserRequest
import com.nsp.dashboard.identity.adapter.rest.request.RefreshTokenRequest
import com.nsp.dashboard.identity.adapter.rest.request.LoginRequest
import com.nsp.dashboard.identity.adapter.rest.request.UpdateUserRequest
import com.nsp.dashboard.identity.adapter.rest.response.LoginResponse
import com.nsp.dashboard.identity.adapter.rest.response.PermissionResponse
import com.nsp.dashboard.identity.adapter.rest.response.SessionResponse
import com.nsp.dashboard.identity.adapter.rest.response.TokenRefreshResponse
import com.nsp.dashboard.identity.adapter.rest.response.UserResponse
import com.nsp.dashboard.identity.domain.ClientDevice
import com.nsp.dashboard.identity.domain.Permission
import com.nsp.dashboard.identity.domain.User
import com.nsp.dashboard.identity.usecase.command.AuthenticateUserInput
import com.nsp.dashboard.identity.usecase.command.AuthenticatedSession
import com.nsp.dashboard.identity.usecase.command.ChangePasswordInput
import com.nsp.dashboard.identity.usecase.command.CreateUserInput
import com.nsp.dashboard.identity.usecase.command.RefreshSessionInput
import com.nsp.dashboard.identity.usecase.command.TokenPair
import com.nsp.dashboard.identity.usecase.command.UpdateUserInput
import com.nsp.dashboard.identity.usecase.query.ConnectedSession
import java.util.UUID

object IdentityRestMapper {
    private const val TOKEN_TYPE = "Bearer"

    fun toInput(request: RefreshTokenRequest, client: ClientDevice) =
        RefreshSessionInput(refreshToken = request.refreshToken, client = client)

    fun toInput(request: LoginRequest, client: ClientDevice) =
        AuthenticateUserInput(email = request.email, password = request.password, client = client)

    fun toResponse(connected: ConnectedSession) = SessionResponse(
        id = connected.session.id,
        userId = connected.user.id,
        userName = connected.user.name,
        userEmail = connected.user.email,
        userRole = connected.user.role,
        device = connected.session.deviceLabel,
        deviceId = connected.session.deviceId,
        userAgent = connected.session.userAgent,
        ip = connected.session.ip,
        createdAt = connected.session.createdAt,
        lastSeenAt = connected.session.lastSeenAt,
        expiresAt = connected.session.expiresAt,
        current = connected.current,
    )

    fun toInput(request: CreateUserRequest) = CreateUserInput(
        name = request.name,
        email = request.email,
        password = request.password,
        role = request.role,
    )

    fun toInput(id: UUID, request: UpdateUserRequest) = UpdateUserInput(
        id = id,
        name = request.name,
        role = request.role,
        active = request.active,
    )

    fun toInput(id: UUID, request: ChangePasswordRequest) =
        ChangePasswordInput(userId = id, newPassword = request.newPassword)

    fun toResponse(session: AuthenticatedSession) = LoginResponse(
        token = session.tokens.accessToken,
        refreshToken = session.tokens.refreshToken,
        type = TOKEN_TYPE,
        userId = session.user.id,
        name = session.user.name,
        email = session.user.email,
        role = session.user.role,
        profileImageUrl = session.user.profileImageUrl,
    )

    fun toResponse(tokens: TokenPair) = TokenRefreshResponse(
        token = tokens.accessToken,
        refreshToken = tokens.refreshToken,
        type = TOKEN_TYPE,
    )

    fun toResponse(user: User) = UserResponse(
        id = user.id,
        name = user.name,
        email = user.email,
        role = user.role,
        active = user.active,
        createdAt = user.createdAt,
        updatedAt = user.updatedAt,
        createdBy = user.createdBy,
        profileImageUrl = user.profileImageUrl,
        lastAccessAt = user.lastAccessAt,
    )

    fun toCurrentResponse(user: User, screens: Set<String>) = com.nsp.dashboard.identity.adapter.rest.response.CurrentUserResponse(
        user.id, user.name, user.email, user.role, user.active, user.createdAt, user.updatedAt,
        user.createdBy, user.profileImageUrl, user.lastAccessAt, screens,
    )

    fun toResponse(permission: Permission) = PermissionResponse(
        id = permission.id,
        name = permission.name,
        description = permission.description,
        active = permission.active,
    )
}
