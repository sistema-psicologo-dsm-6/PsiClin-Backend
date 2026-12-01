package com.edu.psiclinbe.service

import com.edu.psiclinbe.dto.request.PacienteDtoRequest
import com.edu.psiclinbe.dto.response.PacienteDtoResponse
import com.edu.psiclinbe.mapper.PacienteMapper
import com.edu.psiclinbe.repository.PacienteRepository
import org.springframework.stereotype.Service
import java.time.LocalDate

@Service
class PacienteService(
    private val pacienteRepository: PacienteRepository,
    private val pacienteMapper: PacienteMapper
) {

    fun listarTodos(): List<PacienteDtoResponse> =
        ActiveRecordVisibility.filter(pacienteRepository.findAll()) { it.ativo }
            .map(pacienteMapper::toResponse)

    fun listarAtivos(): List<PacienteDtoResponse> =
        pacienteRepository.findByAtivoTrue()
            .map(pacienteMapper::toResponse)

    fun buscarPorId(id: Long): PacienteDtoResponse =
        pacienteRepository.findById(id)
            .orElseThrow { NoSuchElementException("Paciente não encontrado com id: $id") }
            .also {
                ActiveRecordVisibility.requireVisible(
                    it.ativo,
                    "Paciente não encontrado com id: $id"
                )
            }
            .let(pacienteMapper::toResponse)

    fun buscarPorNome(nome: String): List<PacienteDtoResponse> =
        ActiveRecordVisibility.filter(pacienteRepository.buscarPorNomeParcial(nome)) { it.ativo }
            .map(pacienteMapper::toResponse)

    fun buscarPorCpf(cpf: String): PacienteDtoResponse {

        val paciente = pacienteRepository.findByCpf(cpf)
            ?: throw NoSuchElementException(
                "Paciente não encontrado com CPF: $cpf"
            )
        ActiveRecordVisibility.requireVisible(paciente.ativo, "Paciente não encontrado com CPF: $cpf")

        return pacienteMapper.toResponse(paciente)
    }

    fun buscarPorEmail(email: String): PacienteDtoResponse {

        val paciente = pacienteRepository.findByEmail(email)
            ?: throw NoSuchElementException(
                "Paciente não encontrado com e-mail: $email"
            )
        ActiveRecordVisibility.requireVisible(paciente.ativo, "Paciente não encontrado com e-mail: $email")

        return pacienteMapper.toResponse(paciente)
    }

    fun salvar(dto: PacienteDtoRequest): PacienteDtoResponse {

        validarDataNascimento(dto.dataNascimento)

        pacienteRepository.findByCpf(dto.cpf)?.let {
            throw IllegalArgumentException(
                "Já existe um paciente cadastrado com este CPF"
            )
        }

        pacienteRepository.findByEmail(dto.email)?.let {
            throw IllegalArgumentException(
                "Já existe um paciente cadastrado com este e-mail"
            )
        }

        val paciente = pacienteMapper.toModel(dto)

        return pacienteMapper.toResponse(
            pacienteRepository.save(paciente)
        )
    }

    fun atualizar(
        id: Long,
        dto: PacienteDtoRequest
    ): PacienteDtoResponse {

        validarDataNascimento(dto.dataNascimento)

        val paciente = pacienteRepository.findById(id)
            .orElseThrow {
                NoSuchElementException(
                    "Paciente não encontrado com id: $id"
                )
            }

        pacienteRepository.findByCpf(dto.cpf)?.let {
            if (it.id != id) {
                throw IllegalArgumentException(
                    "Já existe outro paciente cadastrado com este CPF"
                )
            }
        }
        ActiveRecordVisibility.requireVisible(paciente.ativo, "Paciente não encontrado com id: $id")

        pacienteRepository.findByEmail(dto.email)?.let {
            if (it.id != id) {
                throw IllegalArgumentException(
                    "Já existe outro paciente cadastrado com este e-mail"
                )
            }
        }

        paciente.apply {
            nome = dto.nome
            cpf = dto.cpf
            dataNascimento = dto.dataNascimento
            email = dto.email
            telefone = dto.telefone
            endereco = dto.endereco
            observacoes = dto.observacoes
            ativo = dto.ativo
        }

        return pacienteMapper.toResponse(
            pacienteRepository.save(paciente)
        )
    }

    fun inativar(id: Long): PacienteDtoResponse {

        val paciente = pacienteRepository.findById(id)
            .orElseThrow {
                NoSuchElementException(
                    "Paciente não encontrado com id: $id"
                )
            }

        paciente.ativo = false

        return pacienteMapper.toResponse(
            pacienteRepository.save(paciente)
        )
    }

    fun deletar(id: Long) {

        if (!pacienteRepository.existsById(id)) {
            throw NoSuchElementException(
                "Paciente não encontrado com id: $id"
            )
        }

        pacienteRepository.deleteById(id)
    }

    private fun validarDataNascimento(dataNascimento: LocalDate) {
        val hoje = LocalDate.now()
        val limiteMinimo = hoje.minusYears(120)
        if (!dataNascimento.isBefore(hoje) || dataNascimento.isBefore(limiteMinimo)) {
            throw IllegalArgumentException(
                "A data de nascimento deve estar entre ${limiteMinimo} e ${hoje.minusDays(1)}"
            )
        }
    }
}