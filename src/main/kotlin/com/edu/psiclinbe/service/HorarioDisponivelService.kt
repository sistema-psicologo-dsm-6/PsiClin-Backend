package com.edu.psiclinbe.service

import com.edu.psiclinbe.dto.request.HorarioDisponivelDtoRequest
import com.edu.psiclinbe.dto.response.HorarioDisponivelDtoResponse
import com.edu.psiclinbe.mapper.HorarioDisponivelMapper
import com.edu.psiclinbe.model.HorarioDisponivel
import com.edu.psiclinbe.model.Psicologo
import com.edu.psiclinbe.model.enums.DiaSemana
import com.edu.psiclinbe.repository.HorarioDisponivelRepository
import com.edu.psiclinbe.repository.PsicologoRepository
import com.edu.psiclinbe.validation.ValidarDataInicioFim
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.Authentication
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Service
import java.time.LocalTime

@Service
class HorarioDisponivelService(
    private val horarioDisponivelRepository: HorarioDisponivelRepository,
    private val psicologoRepository: PsicologoRepository,
    private val horarioDisponivelMapper: HorarioDisponivelMapper,
    private val validarDataInicioFim: ValidarDataInicioFim
) {

    private fun psicologoLogadoSeForPsicologo(authentication: Authentication? = null): Psicologo? {
        val auth = authentication ?: SecurityContextHolder.getContext().authentication ?: return null
        val ehPsicologo = auth.authorities.any { it.authority == "ROLE_PSICOLOGO" }
        if (!ehPsicologo) return null

        val email = auth.name
        return psicologoRepository.findAll()
            .firstOrNull { it.email.equals(email, ignoreCase = true) }
            ?: throw NoSuchElementException("Psicólogo não encontrado para o e-mail: $email")
    }

    @JvmOverloads
    fun listarTodos(
        authentication: Authentication? = null
    ): List<HorarioDisponivelDtoResponse> {
        val psicologoLogado = psicologoLogadoSeForPsicologo(authentication)
        val itens = if (psicologoLogado != null) {
            horarioDisponivelRepository.findByPsicologoId(psicologoLogado.id!!)
                .filter { it.ativo }
        } else {
            horarioDisponivelRepository.findByAtivoTrue()
        }
        return itens.map(horarioDisponivelMapper::toResponse)
    }

    fun listarAtivos(): List<HorarioDisponivelDtoResponse> {
        val psicologoLogado = psicologoLogadoSeForPsicologo()
        val itens = if (psicologoLogado != null) {
            horarioDisponivelRepository.findByPsicologoId(psicologoLogado.id!!)
                .filter { it.ativo }
        } else {
            horarioDisponivelRepository.findByAtivoTrue()
        }
        return itens.map(horarioDisponivelMapper::toResponse)
    }

    @JvmOverloads
    fun listarInativos(
        authentication: Authentication? = null
    ): List<HorarioDisponivelDtoResponse> = emptyList()

    @JvmOverloads
    fun buscarPorId(
        id: Long,
        authentication: Authentication? = null
    ): HorarioDisponivelDtoResponse {
        val horario = horarioDisponivelRepository.findById(id)
            .orElseThrow { NoSuchElementException("Horário disponível não encontrado com id: $id") }
        ActiveRecordVisibility.requireVisible(horario.ativo, "Horário disponível não encontrado com id: $id")
        validarAcessoAoHorario(horario, authentication)
        return horarioDisponivelMapper.toResponse(horario)
    }

    @JvmOverloads
    fun buscarPorDescricao(
        termo: String,
        authentication: Authentication? = null
    ): List<HorarioDisponivelDtoResponse> {
        val psicologoLogado = psicologoLogadoSeForPsicologo(authentication)
        return horarioDisponivelRepository.buscarPorDescricao(termo)
            .filter { it.ativo && (psicologoLogado == null || it.psicologo.id == psicologoLogado.id) }
            .map(horarioDisponivelMapper::toResponse)
    }

    @JvmOverloads
    fun buscarPorPsicologo(
        psicologoId: Long,
        authentication: Authentication? = null
    ): List<HorarioDisponivelDtoResponse> {
        val psicologoLogado = psicologoLogadoSeForPsicologo(authentication)
        if (psicologoLogado != null && psicologoLogado.id != psicologoId) {
            throw AccessDeniedException("Acesso negado aos horários de outro psicólogo")
        }
        return horarioDisponivelRepository.findByPsicologoId(psicologoId)
            .filter { it.ativo }
            .map(horarioDisponivelMapper::toResponse)
    }

    @JvmOverloads
    fun buscarPorPsicologoEDia(
        psicologoId: Long,
        diaSemana: String,
        authentication: Authentication? = null
    ): List<HorarioDisponivelDtoResponse> {
        val psicologoLogado = psicologoLogadoSeForPsicologo(authentication)
        if (psicologoLogado != null && psicologoLogado.id != psicologoId) {
            throw AccessDeniedException("Acesso negado aos horários de outro psicólogo")
        }
        return horarioDisponivelRepository.findByPsicologoIdAndDiaSemana(
            psicologoId,
            DiaSemana.valueOf(diaSemana)
        ).filter { it.ativo }
            .map(horarioDisponivelMapper::toResponse)
    }

    fun salvar(dto: HorarioDisponivelDtoRequest): HorarioDisponivelDtoResponse {
        validarDataInicioFim.validarHorario(dto.horaInicio, dto.horaFim)

        val psicologoLogado = psicologoLogadoSeForPsicologo()
        val psicologo = if (psicologoLogado != null) {
            if (dto.psicologoId != psicologoLogado.id) {
                throw AccessDeniedException("Psicólogo só pode cadastrar horário para o próprio perfil")
            }
            psicologoLogado
        } else {
            buscarPsicologo(dto.psicologoId!!)
        }

        verificarConflitoDeHorario(
            psicologoId = psicologo.id!!,
            diaSemana = dto.diaSemana,
            inicio = dto.horaInicio,
            fim = dto.horaFim,
            horarioIdIgnorar = null
        )

        val horario = horarioDisponivelMapper.toModel(dto, psicologo)
        return horarioDisponivelMapper.toResponse(horarioDisponivelRepository.save(horario))
    }

    fun atualizar(
        id: Long,
        dto: HorarioDisponivelDtoRequest
    ): HorarioDisponivelDtoResponse =
        atualizar(id, dto, null)

    fun atualizar(
        id: Long,
        dto: HorarioDisponivelDtoRequest,
        authentication: Authentication? = null
    ): HorarioDisponivelDtoResponse {
        val isAdmin = authentication?.authorities
            ?.any { it.authority == "ROLE_ADMIN" } == true

        if (dto.ativo != null && !isAdmin) {
            throw AccessDeniedException("Somente ADMIN pode alterar o status")
        }

        val horario = horarioDisponivelRepository.findById(id)
            .orElseThrow {
                NoSuchElementException("Horário disponível não encontrado com id: $id")
            }
        if (!isAdmin && !horario.ativo) {
            throw NoSuchElementException("Horário disponível não encontrado com id: $id")
        }

        validarAcessoAoHorario(horario, authentication)
        validarDataInicioFim.validarHorario(dto.horaInicio, dto.horaFim)

        val psicologoLogado = psicologoLogadoSeForPsicologo(authentication)
        val psicologo = if (psicologoLogado != null) {
            if (dto.psicologoId != psicologoLogado.id) {
                throw AccessDeniedException("Psicólogo só pode alterar horário do próprio perfil")
            }
            psicologoLogado
        } else {
            buscarPsicologo(dto.psicologoId!!)
        }

        verificarConflitoDeHorario(
            psicologoId = psicologo.id!!,
            diaSemana = dto.diaSemana,
            inicio = dto.horaInicio,
            fim = dto.horaFim,
            horarioIdIgnorar = id
        )

        horario.apply {
            this.psicologo = psicologo
            diaSemana = DiaSemana.valueOf(dto.diaSemana)
            horaInicio = dto.horaInicio
            horaFim = dto.horaFim
            descricao = dto.descricao
            dto.ativo?.let { status -> ativo = status }
        }

        return horarioDisponivelMapper.toResponse(horarioDisponivelRepository.save(horario))
    }

    fun deletar(id: Long) {
        val horario = horarioDisponivelRepository.findById(id)
            .orElseThrow {
                NoSuchElementException("Horário disponível não encontrado com id: $id")
            }
        validarAcessoAoHorario(horario)
        horario.ativo = false
        horarioDisponivelRepository.save(horario)
    }

    fun excluirPermanentemente(id: Long) {
        if (horarioDisponivelRepository.excluirPermanentementePorId(id) == 0) {
            throw NoSuchElementException("Horário disponível não encontrado com id: $id")
        }
    }

    private fun validarAcessoAoHorario(
        horario: HorarioDisponivel,
        authentication: Authentication? = null
    ) {
        val psicologoLogado = psicologoLogadoSeForPsicologo(authentication) ?: return
        if (horario.psicologo.id != psicologoLogado.id) {
            throw AccessDeniedException("Acesso negado a horário de outro psicólogo")
        }
    }

    private fun buscarPsicologo(id: Long): Psicologo =
        psicologoRepository.findById(id)
            .orElseThrow {
                NoSuchElementException("Psicólogo não encontrado com id: $id")
            }

    private fun verificarConflitoDeHorario(
        psicologoId: Long,
        diaSemana: String,
        inicio: LocalTime,
        fim: LocalTime,
        horarioIdIgnorar: Long?
    ) {
        val conflito = horarioDisponivelRepository.findByPsicologoIdAndDiaSemana(
            psicologoId,
            DiaSemana.valueOf(diaSemana)
        )
            .filter { it.ativo && it.id != horarioIdIgnorar }
            .any {
                it.horaInicio.isBefore(fim) &&
                    inicio.isBefore(it.horaFim)
            }

        if (conflito) {
            throw IllegalArgumentException(
                "Já existe um horário disponível cadastrado para este psicólogo neste dia e período"
            )
        }
    }
}