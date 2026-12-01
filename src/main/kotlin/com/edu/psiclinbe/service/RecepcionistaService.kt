package com.edu.psiclinbe.service

import com.edu.psiclinbe.dto.request.RecepcionistaDtoRequest
import com.edu.psiclinbe.dto.request.RecepcionistaDtoUpdateRequest
import com.edu.psiclinbe.dto.response.RecepcionistaDtoResponse
import com.edu.psiclinbe.mapper.RecepcionistaMapper
import com.edu.psiclinbe.model.Recepcionista
import com.edu.psiclinbe.model.enums.Role
import com.edu.psiclinbe.repository.RecepcionistaRepository
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service

@Service
class RecepcionistaService(
    private val recepcionistaRepository: RecepcionistaRepository,
    private val recepcionistaMapper: RecepcionistaMapper,
    private val passwordEncoder: PasswordEncoder,
) {
    fun listarTodos(): List<RecepcionistaDtoResponse> =
        ActiveRecordVisibility.filter(recepcionistaRepository.findAll()) { it.ativo }
            .map { recepcionistaMapper.toResponse(it) }

    fun buscarRecepcionista(id: Long): RecepcionistaDtoResponse =
        recepcionistaMapper.toResponse(buscarEntidade(id))

    fun buscarPorEmail(email: String): RecepcionistaDtoResponse {
        val recepcionista = recepcionistaRepository.findByEmail(email)
            ?: throw NoSuchElementException("Recepcionista com e-mail $email não existe")
        ActiveRecordVisibility.requireVisible(
            recepcionista.ativo,
            "Recepcionista com e-mail $email não existe"
        )
        return recepcionistaMapper.toResponse(recepcionista)
    }

    fun cadastrarRecepcionista(
        dto: RecepcionistaDtoRequest
    ): RecepcionistaDtoResponse {

        val recepcionista = recepcionistaMapper.toModel(dto)

        recepcionista.senha = passwordEncoder.encode(dto.senha)!!
        recepcionista.role = Role.RECEPCIONISTA

        val salvo = recepcionistaRepository.save(recepcionista)

        return recepcionistaMapper.toResponse(salvo)
    }

    fun atualizarRecepcionista(id: Long, dto: RecepcionistaDtoUpdateRequest): RecepcionistaDtoResponse {
        val recepcionista = buscarEntidade(id)

        recepcionistaRepository.findByEmail(dto.email)?.let {
            if (it.id != id) throw IllegalArgumentException("Já existe uma recepcionista com este e-mail")
        }

        recepcionistaRepository.findByCpf(dto.cpf)?.let {
            if (it.id != id) throw IllegalArgumentException("Já existe uma recepcionista com este CPF")
        }

        recepcionista.setor = dto.setor
        recepcionista.telefone = dto.telefone
        recepcionista.nome = dto.nome
        recepcionista.email = dto.email
        recepcionista.cpf = dto.cpf
        recepcionista.ativo = dto.ativo
        dto.senha?.takeIf(String::isNotBlank)?.let {
            recepcionista.senha = passwordEncoder.encode(it)!!
        }

        return recepcionistaMapper.toResponse(recepcionistaRepository.save(recepcionista))
    }

    fun atualizarSenha(id: Long, novaSenha: String) {
        require(novaSenha.isNotBlank()) { "A senha não pode estar vazia" }
        val recepcionista = buscarEntidade(id)
        recepcionista.senha = passwordEncoder.encode(novaSenha)!!
        recepcionistaRepository.save(recepcionista)
    }

    fun desativarRecepcionista(id: Long): RecepcionistaDtoResponse {
        val recepcionista = buscarEntidade(id)
        recepcionista.ativo = false
        return recepcionistaMapper.toResponse(recepcionistaRepository.save(recepcionista))
    }

    fun excluirRecepcionista(id: Long) {
        recepcionistaRepository.delete(buscarEntidade(id))
    }

    fun buscarPorSetor(setor: String): List<RecepcionistaDtoResponse> =
        ActiveRecordVisibility.filter(recepcionistaRepository.findBySetorContainingIgnoreCase(setor)) { it.ativo }
            .map { recepcionistaMapper.toResponse(it) }

    fun buscarRecepcionistasAtivos(): List<RecepcionistaDtoResponse> =
        recepcionistaRepository.findByAtivoTrue().map { recepcionistaMapper.toResponse(it) }

    private fun buscarEntidade(id: Long): Recepcionista =
        recepcionistaRepository.findById(id)
            .orElseThrow { NoSuchElementException("Recepcionista $id não existe") }
            .also {
                ActiveRecordVisibility.requireVisible(it.ativo, "Recepcionista $id não existe")
            }
}
