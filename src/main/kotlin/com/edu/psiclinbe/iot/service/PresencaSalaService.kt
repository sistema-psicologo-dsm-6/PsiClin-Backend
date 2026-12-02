package com.edu.psiclinbe.iot.service

import com.edu.psiclinbe.iot.model.PresencaSala
import com.edu.psiclinbe.iot.repository.PresencaSalaRepository
import com.edu.psiclinbe.repository.SalaAtendimentoRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class PresencaSalaService(
    private val salas: SalaAtendimentoRepository,
    private val presencas: PresencaSalaRepository,
) {
    @Transactional(readOnly = true)
    fun consultar(salaId: Long): PresencaSala {
        val sala = salas.findById(salaId).orElseThrow { NoSuchElementException("Sala nao encontrada: $salaId") }
        if (!sala.ativo) throw NoSuchElementException("Sala nao encontrada: $salaId")
        return presencas.findById(salaId).orElseGet { PresencaSala(salaId) }
    }

    @Transactional
    fun registrarSinal(salaId: Long, ativo: Boolean): PresencaSala {
        val presenca = buscarParaAtualizacao(salaId)
        presenca.registrarSinal(ativo)
        return presencas.save(presenca)
    }

    @Transactional
    fun corrigir(salaId: Long, ocupada: Boolean): PresencaSala {
        val presenca = buscarParaAtualizacao(salaId)
        presenca.ocupada = ocupada
        return presencas.save(presenca)
    }

    private fun buscarParaAtualizacao(salaId: Long): PresencaSala {
        val sala = salas.buscarParaAtualizacao(salaId)
        if (sala == null || !sala.ativo) throw NoSuchElementException("Sala nao encontrada: $salaId")
        return presencas.findById(salaId).orElseGet { PresencaSala(salaId) }
    }
}