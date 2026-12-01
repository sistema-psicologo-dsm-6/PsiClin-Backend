package com.edu.psiclinbe.iot.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PresencaSalaTest {
    @Test
    fun `alterna ocupacao apenas em novos pulsos`() {
        val presenca = PresencaSala(salaId = 1)

        presenca.registrarSinal(true)
        assertTrue(presenca.ocupada)
        presenca.registrarSinal(true)
        assertTrue(presenca.ocupada)
        presenca.registrarSinal(false)
        assertTrue(presenca.ocupada)
        presenca.registrarSinal(false)
        assertTrue(presenca.ocupada)
        presenca.registrarSinal(true)
        assertFalse(presenca.ocupada)
    }
}