package com.edu.psiclinbe.security

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.authentication.dao.DaoAuthenticationProvider
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource

@EnableMethodSecurity
@Configuration
class SecurityConfig(
    private val userDetailsService: CustomUserDetailsService,
    private val jwtAuthenticationFilter: JwtAuthenticationFilter,
) {

    private fun writeError(
        response: jakarta.servlet.http.HttpServletResponse,
        status: Int,
        message: String
    ) {
        response.status = status
        response.contentType = "application/json;charset=UTF-8"
        val messageSafe = message.replace("\\", "\\\\").replace("\"", "\\\"")
        response.writer.write("""{"status":$status,"erro":"$messageSafe"}""")
    }

    @Bean
    fun authenticationManager(
        configuration: AuthenticationConfiguration
    ): AuthenticationManager {
        return configuration.authenticationManager
    }

    @Bean
    fun authenticationProvider(
        passwordEncoder: PasswordEncoder
    ): DaoAuthenticationProvider {

        val provider = DaoAuthenticationProvider(userDetailsService)

        provider.setPasswordEncoder(passwordEncoder)

        return provider
    }

    @Bean
    fun corsConfigurationSource(
        @Value("\${app.cors.allowed-origins}") allowedOrigins: String
    ): CorsConfigurationSource {
        val corsConfiguration = CorsConfiguration().apply {
            setAllowedOrigins(allowedOrigins.split(',')
                .map(String::trim)
                .filter(String::isNotEmpty))
            setAllowedMethods(listOf("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"))
            setAllowedHeaders(listOf("Authorization", "Content-Type", "Accept"))
            setAllowCredentials(false)
            setMaxAge(3600)
        }

        return UrlBasedCorsConfigurationSource().apply {
            registerCorsConfiguration("/**", corsConfiguration)
        }
    }

    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        corsConfigurationSource: CorsConfigurationSource
    ): SecurityFilterChain {

        return http
            .cors { it.configurationSource(corsConfigurationSource) }
            .csrf { it.disable() }

            .sessionManagement {
                it.sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS
                )
            }

            .authorizeHttpRequests {

                val admin = "ADMIN"
                val recep = "RECEPCIONISTA"
                val psi = "PSICOLOGO"

                it.requestMatchers(HttpMethod.POST, "/auth/signin", "/auth/signup").permitAll()
                it.requestMatchers(HttpMethod.GET, "/auth/signup/status").permitAll()
                it.requestMatchers(
                    "/v3/api-docs/**",
                    "/swagger-ui/**",
                    "/swagger-ui.html"
                ).permitAll()
                it.requestMatchers("/auth/signout").authenticated()

                 // Somente ADMIN acessa o módulo de funcionários
                 it.requestMatchers("/funcionarios/**").hasRole(admin)

                 // Equipe: leitura para todos, escrita só ADMIN
                 it.requestMatchers(HttpMethod.GET, "/psicologos/**")
                     .hasAnyRole(admin, recep, psi)
                 it.requestMatchers("/psicologos/**").hasRole(admin)
                 it.requestMatchers(HttpMethod.GET, "/recepcionistas/me")
                     .hasAnyRole(admin, recep)
                 it.requestMatchers("/recepcionistas/**").hasRole(admin)

                 // Área clínica: ADMIN e PSICOLOGO
                 it.requestMatchers("/prontuarios/**", "/evolucoes-clinicas/**")
                     .hasAnyRole(admin, psi)

                 // Disponibilidade: PSICOLOGO edita, RECEPCIONISTA consulta
                 it.requestMatchers(
                     HttpMethod.GET,
                     "/horarios-disponiveis/inativos"
                 ).hasRole(admin)
                 it.requestMatchers(
                     HttpMethod.GET,
                     "/horarios-disponiveis/**",
                     "/bloqueios-agenda/**"
                 ).hasAnyRole(admin, recep, psi)
                 it.requestMatchers(
                     HttpMethod.PUT,
                     "/horarios-disponiveis/**"
                 ).hasAnyRole(admin, psi)
                 it.requestMatchers(
                     HttpMethod.DELETE,
                     "/horarios-disponiveis/**"
                 ).hasRole(admin)
                 it.requestMatchers(
                     "/horarios-disponiveis/**",
                     "/bloqueios-agenda/**"
                 ).hasAnyRole(admin, psi)

                 // Financeiro: ADMIN e RECEPCIONISTA
                 it.requestMatchers("/pagamentos/**")
                     .hasAnyRole(admin, recep)

                 // Operação: PSICOLOGO consulta, RECEPCIONISTA gerencia
                 it.requestMatchers(
                     HttpMethod.GET,
                     "/agendas/**",
                     "/pacientes/**",
                     "/convenios/**",
                     "/salas-atendimento/**",
                     "/tipos-atendimento/**"
                 ).hasAnyRole(admin, recep, psi)
                 it.requestMatchers(
                     "/agendas/**",
                     "/pacientes/**",
                     "/convenios/**",
                     "/salas-atendimento/**",
                     "/tipos-atendimento/**"
                 ).hasAnyRole(admin, recep)

                 // Rotas de autenticação públicas
                 it.requestMatchers("/auth/**").permitAll()

                 it.anyRequest().denyAll()

//                it.anyRequest().permitAll()
            }

            .exceptionHandling {
                it.authenticationEntryPoint { request, response, _ ->
                    val message = if (request.getHeader("Authorization").isNullOrBlank()) {
                        "Bearer ausente"
                    } else {
                        "Token inválido ou expirado"
                    }
                    writeError(response, 401, message)
                }
                it.accessDeniedHandler { _, response, _ ->
                    writeError(response, 403, "Acesso negado para este perfil")
                }
            }

            .addFilterBefore(
                jwtAuthenticationFilter,
                UsernamePasswordAuthenticationFilter::class.java
            )
            .build()
    }
}