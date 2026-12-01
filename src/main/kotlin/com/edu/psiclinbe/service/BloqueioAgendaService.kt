package com.edu.psiclinbe.service

import com.edu.psiclinbe.dto.request.BloqueioAgendaDtoRequest
import com.edu.psiclinbe.dto.response.BloqueioAgendaDtoResponse
import com.edu.psiclinbe.mapper.BloqueioAgendaMapper
import com.edu.psiclinbe.model.BloqueioAgenda
import com.edu.psiclinbe.model.Psicologo
import com.edu.psiclinbe.repository.BloqueioAgendaRepository
import com.edu.psiclinbe.repository.PsicologoRepository
import com.edu.psiclinbe.validation.ValidarDataInicioFim
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Service
import java.time.LocalDateTime

@Service
class BloqueioAgendaService(
    private val bloqueioAgendaRepository: BloqueioAgendaRepository,
    private val psicologoRepository: PsicologoRepository,
    private val bloqueioAgendaMapper: BloqueioAgendaMapper,
    private val validarDataInicioFim: ValidarDataInicioFim
) {

    private fun psicologoLogadoSeForPsicologo(): Psicologo? {
        val auth = SecurityContextHolder.getContext().authentication ?: return null
        val ehPsicologo = auth.authorities.any { it.authority == "ROLE_PSICOLOGO" }
        if (!ehPsicologo) return null

        val email = auth.name
        return psicologoRepository.findAll()
            .firstOrNull { it.email.equals(email, ignoreCase = true) }
            ?: throw NoSuchElementException("Psicólogo não encontrado para o e-mail: $email")
    }

    fun listarTodos(): List<BloqueioAgendaDtoResponse> {
        val psicologoLogado = psicologoLogadoSeForPsicologo()
        val itens = if (psicologoLogado != null) {
            bloqueioAgendaRepository.findByPsicologoIdAndAtivoTrue(psicologoLogado.id!!)
        } else {
            bloqueioAgendaRepository.findAllByAtivoTrue()
        }
        return itens.map(bloqueioAgendaMapper::toResponse)
    }

    fun buscarPorId(id: Long): BloqueioAgendaDtoResponse {
        val bloqueio = buscarEntidadeAtiva(id)
        validarAcessoAoBloqueio(bloqueio)
        return bloqueioAgendaMapper.toResponse(bloqueio)
    }

    fun buscarPorMotivo(termo: String): List<BloqueioAgendaDtoResponse> {
        val psicologoLogado = psicologoLogadoSeForPsicologo()
        return bloqueioAgendaRepository.buscarPorMotivo(termo)
            .filter { psicologoLogado == null || it.psicologo.id == psicologoLogado.id }
            .map(bloqueioAgendaMapper::toResponse)
    }

    fun buscarPorPsicologo(psicologoId: Long): List<BloqueioAgendaDtoResponse> {
        val psicologoLogado = psicologoLogadoSeForPsicologo()
        if (psicologoLogado != null && psicologoLogado.id != psicologoId) {
            throw AccessDeniedException("Acesso negado aos bloqueios de outro psicólogo")
        }
        return bloqueioAgendaRepository.findByPsicologoIdAndAtivoTrue(psicologoId)
            .map(bloqueioAgendaMapper::toResponse)
    }

    fun buscarPorPeriodo(
        inicio: LocalDateTime,
        fim: LocalDateTime
    ): List<BloqueioAgendaDtoResponse> {
        val psicologoLogado = psicologoLogadoSeForPsicologo()
        return bloqueioAgendaRepository.findByDataHoraInicioBetween(inicio, fim)
            .filter { psicologoLogado == null || it.psicologo.id == psicologoLogado.id }
            .map(bloqueioAgendaMapper::toResponse)
    }

    fun salvar(dto: BloqueioAgendaDtoRequest): BloqueioAgendaDtoResponse {
        validarDataInicioFim.validarHorario(
            dto.dataHoraInicio.toLocalTime(),
            dto.dataHoraFim.toLocalTime()
        )

        val psicologoLogado = psicologoLogadoSeForPsicologo()
        val psicologo = if (psicologoLogado != null) {
            if (dto.psicologoId != psicologoLogado.id) {
                throw AccessDeniedException("Psicólogo só pode criar bloqueio para o próprio perfil")
            }
            psicologoLogado
        } else {
            psicologoRepository.findById(dto.psicologoId)
                .orElseThrow {
                    NoSuchElementException("Psicólogo não encontrado com o id: ${dto.psicologoId}")
                }
        }

        verificarConflitoDeHorario(
            psicologoId = psicologo.id!!,
            inicio = dto.dataHoraInicio,
            fim = dto.dataHoraFim,
            bloqueioIdIgnorar = null
        )

        val bloqueio = bloqueioAgendaMapper.toModel(dto, psicologo)
        return bloqueioAgendaMapper.toResponse(bloqueioAgendaRepository.save(bloqueio))
    }

    fun atualizar(
        id: Long,
        dto: BloqueioAgendaDtoRequest
    ): BloqueioAgendaDtoResponse {
        val bloqueio = buscarEntidadeAtiva(id)
        validarAcessoAoBloqueio(bloqueio)

        validarDataInicioFim.validarHorario(
            dto.dataHoraInicio.toLocalTime(),
            dto.dataHoraFim.toLocalTime()
        )

        val psicologoLogado = psicologoLogadoSeForPsicologo()
        val psicologo = if (psicologoLogado != null) {
            if (dto.psicologoId != psicologoLogado.id) {
                throw AccessDeniedException("Psicólogo só pode alterar bloqueio do próprio perfil")
            }
            psicologoLogado
        } else {
            psicologoRepository.findById(dto.psicologoId)
                .orElseThrow {
                    NoSuchElementException("Psicólogo não encontrado com o id: ${dto.psicologoId}")
                }
        }

        verificarConflitoDeHorario(
            psicologoId = psicologo.id!!,
            inicio = dto.dataHoraInicio,
            fim = dto.dataHoraFim,
            bloqueioIdIgnorar = id
        )

        bloqueio.apply {
            this.psicologo = psicologo
            this.dataHoraInicio = dto.dataHoraInicio
            this.dataHoraFim = dto.dataHoraFim
            this.motivo = dto.motivo
            this.ativo = dto.ativo
        }

        return bloqueioAgendaMapper.toResponse(bloqueioAgendaRepository.save(bloqueio))
    }

    fun deletar(id: Long) {
        val bloqueio = buscarEntidadeAtiva(id)
        validarAcessoAoBloqueio(bloqueio)
        bloqueio.ativo = false
        bloqueioAgendaRepository.save(bloqueio)
    }

    fun excluirPermanentemente(id: Long) {
        if (!bloqueioAgendaRepository.existsById(id)) {
            throw NoSuchElementException("Bloqueio de agenda não encontrado com id: $id")
        }
        bloqueioAgendaRepository.deleteById(id)
    }

    private fun validarAcessoAoBloqueio(bloqueio: BloqueioAgenda) {
        val psicologoLogado = psicologoLogadoSeForPsicologo() ?: return
        if (bloqueio.psicologo.id != psicologoLogado.id) {
            throw AccessDeniedException("Acesso negado a bloqueio de outro psicólogo")
        }
    }

    private fun verificarConflitoDeHorario(
        psicologoId: Long,
        inicio: LocalDateTime,
        fim: LocalDateTime,
        bloqueioIdIgnorar: Long?
    ) {
        val conflito = bloqueioAgendaRepository
            .findByPsicologoIdAndAtivoTrue(psicologoId)
            .filter { it.id != bloqueioIdIgnorar }
            .any { existente ->
                existente.dataHoraInicio.isBefore(fim) &&
                    inicio.isBefore(existente.dataHoraFim)
            }

        if (conflito) {
            throw IllegalArgumentException(
                "Já existe um bloqueio para este psicólogo neste horário"
            )
        }
    }

    private fun buscarEntidadeAtiva(id: Long): BloqueioAgenda =
        bloqueioAgendaRepository.findByIdAndAtivoTrue(id)
            ?: throw NoSuchElementException("Bloqueio não encontrado com id: $id")
}