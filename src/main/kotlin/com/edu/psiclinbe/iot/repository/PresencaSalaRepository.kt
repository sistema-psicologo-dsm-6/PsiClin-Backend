package com.edu.psiclinbe.iot.repository

import com.edu.psiclinbe.iot.model.PresencaSala
import org.springframework.data.jpa.repository.JpaRepository

interface PresencaSalaRepository : JpaRepository<PresencaSala, Long>