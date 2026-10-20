package com.nsp.dashboard.identity.config

import com.nsp.dashboard.identity.adapter.security.JwtAuthenticationFilter
import com.nsp.dashboard.identity.adapter.security.JwtTokenProvider
import com.nsp.dashboard.identity.adapter.security.RestSecurityErrorHandlers
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.port.PermissionRepositoryPort
import com.nsp.dashboard.identity.usecase.port.TokenProviderPort
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.security.authorization.AuthorizationDecision
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.core.annotation.AnnotationTemplateExpressionDefaults
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource
import java.time.Clock
import java.time.Duration

@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties(IdentitySecurityProperties::class)
class IdentitySecurityConfig {

    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        tokenProvider: TokenProviderPort,
        users: UserRepositoryPort,
        permissions: PermissionRepositoryPort,
        errorHandlers: RestSecurityErrorHandlers,
    ): SecurityFilterChain {
        http
            .csrf { it.disable() } // API stateless com token no cabeçalho: não há cookie de sessão a proteger.
            .cors { }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .formLogin { it.disable() }
            .httpBasic { it.disable() }
            .logout { it.disable() }
            .authorizeHttpRequests {
                it.requestMatchers(*PUBLIC_PATHS).permitAll()
                // O colaborador de monitoramento só alcança a própria sessão e o monitoramento.
                it.requestMatchers("/auth/**", "/monitoring/**").authenticated()
                it.requestMatchers(HttpMethod.GET, "/users/me").authenticated()
                it.anyRequest().access { authentication, _ ->
                    val user = authentication.get().principal as? AuthenticatedUser
                    AuthorizationDecision(user != null && user.role != Role.COLLABORATOR)
                }
            }
            .exceptionHandling {
                it.authenticationEntryPoint(errorHandlers)
                it.accessDeniedHandler(errorHandlers)
            }
            .addFilterBefore(
                JwtAuthenticationFilter(tokenProvider, users, permissions),
                UsernamePasswordAuthenticationFilter::class.java,
            )
        return http.build()
    }

    @Bean
    fun tokenProvider(properties: IdentitySecurityProperties, clock: Clock): TokenProviderPort =
        JwtTokenProvider(
            secret = properties.jwtSecret,
            accessTokenTtl = Duration.ofMinutes(properties.accessTokenTtlMinutes),
            refreshTokenTtl = Duration.ofDays(properties.refreshTokenTtlDays),
            clock = clock,
        )

    @Bean
    fun corsConfigurationSource(properties: IdentitySecurityProperties): CorsConfigurationSource {
        val configuration = CorsConfiguration().apply {
            allowedOrigins = properties.allowedOrigins
            allowedMethods = listOf("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
            allowedHeaders = listOf(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE, "X-Request-Id")
            exposedHeaders = listOf("X-Request-Id")
        }
        return UrlBasedCorsConfigurationSource().apply { registerCorsConfiguration("/**", configuration) }
    }

    companion object {
        private val PUBLIC_PATHS = arrayOf(
            "/auth/login",
            "/auth/refresh",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/actuator/health",
            "/actuator/info",
        )

        /** Habilita o `{value}` de `@RequiresPermission` dentro do `@PreAuthorize` que ela carrega. */
        @Bean
        @JvmStatic
        fun annotationTemplateExpressionDefaults() = AnnotationTemplateExpressionDefaults()
    }
}
