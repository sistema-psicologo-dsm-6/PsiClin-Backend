package com.edu.psiclinbe.iot.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table

@Entity
@Table(name = "presenca_sala")
class PresencaSala(
    @Id
    val salaId: Long,
    @Column(nullable = false)
    var ocupada: Boolean = false,
    @Column(nullable = false)
    var sinalAtivo: Boolean = false,
) {
    fun registrarSinal(ativo: Boolean) {
        if (ativo && !sinalAtivo) {
            ocupada = !ocupada
        }
        sinalAtivo = ativo
    }
}