package com.edu.psiclinbe.iot.controller

import com.edu.psiclinbe.iot.dto.CorrigirPresencaRequest
import com.edu.psiclinbe.iot.dto.PresencaSalaResponse
import com.edu.psiclinbe.iot.model.PresencaSala
import com.edu.psiclinbe.iot.service.PresencaSalaService
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import jakarta.validation.constraints.NotNull
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/salas-atendimento/{salaId}/presenca")
@SecurityRequirement(name = "bearerAuth")
class PresencaSalaController(private val service: PresencaSalaService) {
    @GetMapping
    fun consultar(@PathVariable salaId: Long): PresencaSalaResponse = response(service.consultar(salaId))

    @PutMapping
    fun corrigir(@PathVariable salaId: Long, @RequestBody request: CorrigirPresencaRequest): PresencaSalaResponse =
        response(service.corrigir(salaId, requireNotNull(request.ocupada)))

    private fun response(presenca: PresencaSala) =
        PresencaSalaResponse(presenca.salaId, presenca.ocupada, presenca.sinalAtivo)
}