package com.edu.psiclinbe.security

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class JwtUtilTest {
    private val segredo = "D9uduj3wXGpwLZbWZMGJm5frSz355LPqcBB1KQHisURN6O1n5niiGs6ZlVWp3Evp"
    private val util = JwtUtil(segredo)

    @Test
    fun `token emitido possui subject role e validade`() {
        val token = util.generateToken("admin@example.com", "ADMIN")

        assertEquals("admin@example.com", util.extractUsername(token))
        assertEquals("ADMIN", util.extractRole(token))
        assertTrue(util.validateToken(token, "admin@example.com"))
        assertFalse(util.validateToken(token, "outro@example.com"))
    }

    @Test
    fun `token com segredo diferente e subject incorreto sao rejeitados`() {
        val token = util.generateToken("admin@example.com", "ADMIN")
        val outroUtil = JwtUtil("outra-chave-com-pelo-menos-trinta-e-seis-caracteres!!")

        assertFalse(outroUtil.validateToken(token, "admin@example.com"))
    }
}
