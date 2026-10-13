package com.nsp.dashboard

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.boot.SpringApplication
import kotlin.system.exitProcess

@SpringBootApplication
class DashboardApplication

fun main(args: Array<String>) {
	val context = runApplication<DashboardApplication>(*args)
    if ("migration" in context.environment.activeProfiles) {
        exitProcess(SpringApplication.exit(context))
    }
}
