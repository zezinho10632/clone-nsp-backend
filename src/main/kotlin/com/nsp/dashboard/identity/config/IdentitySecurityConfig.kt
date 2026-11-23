package com.nsp.dashboard.identity.config

import com.nsp.dashboard.identity.adapter.security.JwtAuthenticationFilter
import com.nsp.dashboard.identity.adapter.security.JwtTokenProvider
import com.nsp.dashboard.identity.adapter.security.RestSecurityErrorHandlers
import com.nsp.dashboard.identity.usecase.port.TokenProviderPort
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import com.nsp.dashboard.identity.usecase.port.UserSessionRepositoryPort
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.security.authorization.AuthorizationDecision
import com.nsp.dashboard.identity.domain.RefreshReusePolicy
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.domain.ScreenCatalog
import com.nsp.dashboard.identity.domain.SessionLifetime
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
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
        access: com.nsp.dashboard.identity.usecase.query.ResolveScreenAccessQuery,
        errorHandlers: RestSecurityErrorHandlers,
        sessions: UserSessionRepositoryPort,
        clock: Clock,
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
                // O colaborador só alcança a própria sessão, o monitoramento e o assistente, a não ser que o administrador
                // tenha liberado para ele uma tela de outro sistema (aí valem as permissões de cada endpoint).
                it.requestMatchers("/auth/**", "/monitoring/**", "/assistant/**").authenticated()
                it.requestMatchers(HttpMethod.GET, "/users/me", "/access/me").authenticated()
                // "Meus dispositivos": cada pessoa vê e encerra as próprias sessões, inclusive o colaborador.
                it.requestMatchers("/users/me/sessions", "/users/me/sessions/*").authenticated()
                // Carregar planilha da Cirurgia Segura: a conta do assistente (só a tela 'distribuicao') passa daqui e quem decide
                // é o @PreAuthorize do controller (SURGERY_CENTRAL_VIEW ou MONITORING_DISTRIBUTION_MANAGE). Vale também para desfazer carga
                // e colunas ensinadas (V36), que ficam sob /surgery/import e usam a mesma permissão. Nada mais de /surgery/**.
                it.requestMatchers("/surgery/import", "/surgery/import/**").authenticated()
                // A Cirurgia Segura libera para o colaborador só as rotas dela; as demais seguem exigindo tela do Dashboard.
                it.requestMatchers("/surgery/**").access { authentication, _ ->
                    val user = authentication.get().principal as? AuthenticatedUser
                    AuthorizationDecision(user != null && (user.role != Role.COLLABORATOR ||
                        user.screens.any { ScreenCatalog.require(it).system == "Cirurgia Segura" }))
                }
                // Carregar planilha do Parto Seguro: mesma regra da Cirurgia Segura (decide o @PreAuthorize do controller).
                it.requestMatchers("/birth/import", "/birth/import/**").authenticated()
                it.requestMatchers("/birth/**").access { authentication, _ ->
                    val user = authentication.get().principal as? AuthenticatedUser
                    AuthorizationDecision(user != null && (user.role != Role.COLLABORATOR ||
                        user.screens.any { ScreenCatalog.require(it).system == "Parto Seguro" }))
                }
                it.anyRequest().access { authentication, _ ->
                    val user = authentication.get().principal as? AuthenticatedUser
                    AuthorizationDecision(user != null && (user.role != Role.COLLABORATOR ||
                        user.screens.any { ScreenCatalog.require(it).system !in OWN_GATE_SYSTEMS }))
                }
            }
            .exceptionHandling {
                it.authenticationEntryPoint(errorHandlers)
                it.accessDeniedHandler(errorHandlers)
            }
            .addFilterBefore(
                JwtAuthenticationFilter(tokenProvider, users, access, sessions, clock),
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
    fun sessionLifetime(properties: IdentitySecurityProperties) = SessionLifetime(Duration.ofDays(properties.sessionMaxDays))

    @Bean
    fun refreshReusePolicy(properties: IdentitySecurityProperties) = RefreshReusePolicy(Duration.ofSeconds(properties.refreshReuseGraceSeconds))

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
        /** Sistemas cujas telas não abrem o restante da API para o colaborador: cada um tem a sua própria regra acima. */
        private val OWN_GATE_SYSTEMS = setOf("Monitoramento", "Cirurgia Segura", "Parto Seguro")
        private val PUBLIC_PATHS = arrayOf(
            "/auth/login",
            "/auth/refresh",
            "/auth/logout",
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
