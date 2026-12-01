package com.edu.psiclinbe.security

import jakarta.servlet.FilterChain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.core.context.SecurityContextHolder

class JwtAuthenticationFilterTest {
    @Test
    fun `header bearer autentica token emitido pelo sistema`() {
        val segredo = "D9uduj3wXGpwLZbWZMGJm5frSz355LPqcBB1KQHisURN6O1n5niiGs6ZlVWp3Evp"
        val jwtUtil = JwtUtil(segredo)
        val userDetailsService = org.mockito.Mockito.mock(CustomUserDetailsService::class.java)
        val filtro = JwtAuthenticationFilter(jwtUtil, userDetailsService)
        val token = jwtUtil.generateToken("admin@example.com", "ADMIN")
        val request = MockHttpServletRequest().apply {
            addHeader("Authorization", "Bearer $token")
        }
        val response = MockHttpServletResponse()

        SecurityContextHolder.clearContext()
        filtro.doFilter(request, response, FilterChain { _, _ -> })

        assertNotNull(SecurityContextHolder.getContext().authentication)
        assertEquals("admin@example.com", SecurityContextHolder.getContext().authentication?.name)
    }
}
