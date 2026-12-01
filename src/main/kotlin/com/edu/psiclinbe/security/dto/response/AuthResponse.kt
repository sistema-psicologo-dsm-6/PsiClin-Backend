package com.edu.psiclinbe.security.dto.response

import com.edu.psiclinbe.model.enums.Role

data class AuthResponse(
    val token: String,
    val role: Role,
)
