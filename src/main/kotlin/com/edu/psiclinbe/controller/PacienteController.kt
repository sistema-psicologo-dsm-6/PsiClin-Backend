package com.edu.psiclinbe.controller

import com.edu.psiclinbe.dto.request.PacienteDtoRequest
import com.edu.psiclinbe.dto.response.PacienteDtoResponse
import com.edu.psiclinbe.mapper.PacienteMapper
import com.edu.psiclinbe.service.PacienteService
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/pacientes")
@Tag(name = "Pacientes", description = "Cadastro e gestão de pacientes")
@SecurityRequirement(name = "bearerAuth")
class PacienteController(
    private val mapper: PacienteMapper,
    private val pacienteService: PacienteService,

    ) {
    @GetMapping
    fun index(): ResponseEntity<List<PacienteDtoResponse>> =
        ResponseEntity.ok(
            pacienteService.listarTodos()
        )

    @GetMapping("/ativos")
    fun indexActive(): ResponseEntity<List<PacienteDtoResponse>> =
        ResponseEntity.ok(
            pacienteService.listarAtivos()
        )

    @GetMapping("/por-nome")
    fun indexByName(
        @RequestParam nome: String,
    ): ResponseEntity<List<PacienteDtoResponse>> =
        ResponseEntity.ok(
            pacienteService.buscarPorNome(nome)
        )

    @GetMapping("/por-cpf")
    fun showByCpf(
        @RequestParam cpf: String,
    ): ResponseEntity<PacienteDtoResponse> =
        ResponseEntity.ok(
            pacienteService.buscarPorCpf(cpf)
        )

    @GetMapping("/por-email")
    fun showByEmail(
        @RequestParam email: String,
    ): ResponseEntity<PacienteDtoResponse> =
        ResponseEntity.ok(
            pacienteService.buscarPorEmail(email)
        )

    @GetMapping("/{id}")
    fun show(
        @PathVariable id: Long,
    ): ResponseEntity<PacienteDtoResponse> =
        ResponseEntity.ok(
            pacienteService.buscarPorId(id)
        )

    @PostMapping
    fun store(
        @Valid @RequestBody dto: PacienteDtoRequest
    ): ResponseEntity<PacienteDtoResponse> =
        ResponseEntity.status(HttpStatus.CREATED)
            .body(
                pacienteService.salvar(dto)
            )

    @PutMapping("/{id}")
    fun update(
        @PathVariable id: Long,
        @Valid @RequestBody dto: PacienteDtoRequest
    ): ResponseEntity<PacienteDtoResponse> =
        ResponseEntity.ok(
            pacienteService.atualizar(id, dto)
        )

    @DeleteMapping("/{id}/inativar")
    fun deactivate(
        @PathVariable id: Long,
    ): ResponseEntity<PacienteDtoResponse> =
        ResponseEntity.ok(
            pacienteService.inativar(id),
        )

    @DeleteMapping("/{id}", "/destroy/{id}")
    fun destroy(
        @PathVariable id: Long,
    ): ResponseEntity<Void>{
        pacienteService.deletar(id)
        return ResponseEntity.noContent().build()
    }

}