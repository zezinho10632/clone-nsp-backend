package com.nsp.dashboard.identity.adapter.rest

import com.nsp.dashboard.identity.adapter.rest.response.PermissionResponse
import com.nsp.dashboard.identity.usecase.query.ListPermissionsQuery
import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.ApiResponse
import com.nsp.dashboard.shared.web.PageParams
import com.nsp.dashboard.shared.web.PageResponse
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.data.domain.Sort
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Tag(name = "permissions")
@RestController
@RequestMapping("/permissions")
class PermissionController(
    private val listPermissions: ListPermissionsQuery,
) {
    @GetMapping
    @RequiresPermission("PERMISSION_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "permissionList")
    fun list(
        @RequestParam(required = false) page: Int?,
        @RequestParam(required = false) size: Int?,
    ): ApiResponse<PageResponse<PermissionResponse>> =
        ApiResponse.ok(
            PageResponse.from(listPermissions.execute(PageParams.of(page, size, Sort.by("sortOrder"))), IdentityRestMapper::toResponse),
        )
}
