package com.edu.psiclinbe.security

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import org.slf4j.LoggerFactory

@Component
class JwtAuthenticationFilter(
    private val jwtUtil: JwtUtil,
    private val userDetailsService: CustomUserDetailsService
) : OncePerRequestFilter() {

    private val logger = LoggerFactory.getLogger(javaClass)

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {

        val authHeader = request.getHeader("Authorization")?.trim()

        if (authHeader == null || authHeader.length <= 7) {
            filterChain.doFilter(request, response)
            return
        }

        val esquemaSeparado = authHeader.split(Regex("\\s+"), limit = 2)
        if (esquemaSeparado.size != 2 ||
            !esquemaSeparado[0].equals("Bearer", ignoreCase = true)
        ) {
            filterChain.doFilter(request, response)
            return
        }

        var token = esquemaSeparado[1].trim()
            .removePrefix("\"").removeSuffix("\"")
            .filterNot(Char::isWhitespace)

        while (token.regionMatches(0, "Bearer ", 0, 7, true)) {
            token = token.substring(7).trim()
                .removePrefix("\"").removeSuffix("\"")
                .filterNot(Char::isWhitespace)
        }

        val email = try {
            jwtUtil.extractUsername(token)
        } catch (e: Exception) {
            logger.warn("JWT rejeitado: assinatura, formato ou expiracao invalidos ({})", e.javaClass.simpleName)
            null
        }

        if (
            email != null &&
            !token.isBlank() &&
            SecurityContextHolder.getContext().authentication == null
        ) {
            val userDetails = runCatching {
                userDetailsService.loadUserByUsername(email)
            }.getOrNull()

            val principal = userDetails
            val authorities = userDetails?.authorities
                ?: jwtUtil.extractRole(token)
                    ?.takeIf { it in listOf("ADMIN", "RECEPCIONISTA", "PSICOLOGO") }
                    ?.let { listOf(SimpleGrantedAuthority("ROLE_$it")) }

            if (
                authorities != null
            ) {
                val authentication = UsernamePasswordAuthenticationToken(
                    principal ?: email,
                    null,
                    authorities
                )

                authentication.details =
                    WebAuthenticationDetailsSource().buildDetails(request)

                SecurityContextHolder.getContext().authentication = authentication
            }
        }

        filterChain.doFilter(request, response)
    }
}