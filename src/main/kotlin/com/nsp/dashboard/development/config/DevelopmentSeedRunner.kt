package com.nsp.dashboard.development.config

import com.nsp.dashboard.development.usecase.command.LoadDevelopmentSeedUseCase
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component

@Component
@Profile("dev")
class DevelopmentSeedRunner(private val load: LoadDevelopmentSeedUseCase) : ApplicationRunner {
    override fun run(args: ApplicationArguments) { load.execute() }
}
