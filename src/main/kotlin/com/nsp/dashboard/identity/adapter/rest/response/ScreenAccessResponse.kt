package com.nsp.dashboard.identity.adapter.rest.response

import com.nsp.dashboard.identity.domain.Role

data class ScreenResponse(val key: String, val name: String, val system: String, val adminOnly: Boolean)
data class RoleScreenAccessResponse(val role: Role, val screens: Map<String, Boolean>)
data class UserScreenAccessResponse(val screen: String, val inherited: Boolean, val override: Boolean?, val effective: Boolean)
data class MyScreenAccessResponse(val screens: Set<String>)
