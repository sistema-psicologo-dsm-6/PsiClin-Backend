package com.edu.psiclinbe.iot.service

import com.edu.psiclinbe.model.SalaAtendimento
import com.edu.psiclinbe.repository.SalaAtendimentoRepository
import com.edu.psiclinbe.iot.model.PresencaSala
import com.edu.psiclinbe.iot.repository.PresencaSalaRepository
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import java.util.Optional
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PresencaSalaServiceTest {
    private val salas = Mockito.mock(SalaAtendimentoRepository::class.java)
    private val presencas = Mockito.mock(PresencaSalaRepository::class.java)
    private val service = PresencaSalaService(salas, presencas)
    private val sala = SalaAtendimento(id = 1, nome = "Sala", descricao = "Sala", capacidade = 1)

    @Test
    fun `registra pulsos e preserva o sinal ao corrigir a ocupacao`() {
        val presenca = PresencaSala(1)
        Mockito.`when`(salas.buscarParaAtualizacao(1)).thenReturn(sala)
        Mockito.`when`(presencas.findById(1)).thenReturn(Optional.of(presenca))
        Mockito.`when`(presencas.save(presenca)).thenReturn(presenca)

        assertTrue(service.registrarSinal(1, true).ocupada)
        assertTrue(service.corrigir(1, false).sinalAtivo)
        assertEquals(false, service.registrarSinal(1, true).ocupada)
        service.registrarSinal(1, false)
        assertTrue(service.registrarSinal(1, true).ocupada)
    }

    @Test
    fun `consulta sala sem sinais e rejeita sala ausente ou inativa`() {
        Mockito.`when`(salas.findById(1)).thenReturn(Optional.of(sala))
        Mockito.`when`(presencas.findById(1)).thenReturn(Optional.empty())
        assertEquals(false, service.consultar(1).ocupada)
        assertFailsWith<NoSuchElementException> { service.registrarSinal(2, true) }
        sala.ativo = false
        assertFailsWith<NoSuchElementException> { service.consultar(1) }
    }
}