package com.nsp.dashboard.organization.domain

import java.util.Locale

object OrganizationNames {
    fun normalize(name: String): String = name.trim().lowercase(Locale.ROOT)
    fun validate(name: String): String {
        require(name.isNotBlank() && name.length in 1..120) { "nome deve ter entre 1 e 120 caracteres" }
        return name.trim()
    }
}
