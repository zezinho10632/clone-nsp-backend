package com.nsp.dashboard.migration.config

import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile
import org.springframework.core.env.Environment

@Configuration(proxyBeanMethods = false)
@Profile("migration")
class MigrationProfileGuard(environment: Environment) {
    init {
        require(environment.activeProfiles.none { it == "dev" || it == "test" }) {
            "O perfil migration não pode ser combinado com dev ou test"
        }
    }
}
