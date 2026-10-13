package com.nsp.dashboard.files.config

import com.nsp.dashboard.files.adapter.rest.SpreadsheetUploadResolver
import org.springframework.context.annotation.Configuration
import org.springframework.web.method.support.HandlerMethodArgumentResolver
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

@Configuration
class FilesWebConfig(private val resolver: SpreadsheetUploadResolver) : WebMvcConfigurer {
    override fun addArgumentResolvers(resolvers: MutableList<HandlerMethodArgumentResolver>) { resolvers.add(resolver) }
}
