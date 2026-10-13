package com.nsp.dashboard.identity.usecase.port

interface PasswordHasherPort {
    fun hash(rawPassword: String): String

    fun matches(rawPassword: String, hash: String): Boolean
}
