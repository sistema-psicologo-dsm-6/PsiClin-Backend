package com.edu.psiclinbe.iot.dto

import jakarta.validation.constraints.NotNull

data class PresencaSalaResponse(
    val salaId: Long,
    val ocupada: Boolean,
    val sinalAtivo: Boolean,
)

data class CorrigirPresencaRequest(
    @field:NotNull val ocupada: Boolean?,
)
