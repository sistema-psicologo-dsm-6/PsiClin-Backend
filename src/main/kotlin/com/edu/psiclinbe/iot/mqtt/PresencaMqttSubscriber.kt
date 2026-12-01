package com.edu.psiclinbe.iot.mqtt

import com.edu.psiclinbe.iot.service.PresencaSalaService
import jakarta.annotation.PreDestroy
import org.eclipse.paho.client.mqttv3.MqttCallback
import org.eclipse.paho.client.mqttv3.MqttClient
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.nio.charset.StandardCharsets
import java.util.UUID

@Component
@EnableScheduling
@ConditionalOnProperty(prefix = "app.mqtt", name = ["enabled"], havingValue = "true")
class PresencaMqttSubscriber(
    private val service: PresencaSalaService,
    @Value("\${app.mqtt.broker-url}") brokerUrl: String,
    @Value("\${app.mqtt.topic-prefix}") private val topicPrefix: String,
    @Value("\${app.mqtt.username:}") username: String,
    @Value("\${app.mqtt.password:}") password: String,
) : MqttCallback {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val client = MqttClient(brokerUrl, "psiclin-" + UUID.randomUUID(), MemoryPersistence())
    private val options = MqttConnectOptions().apply {
        isCleanSession = true
        connectionTimeout = 5
        if (username.isNotBlank()) {
            userName = username
            this.password = password.toCharArray()
        }
    }

    init {
        require(topicPrefix.isNotBlank() && !topicPrefix.contains('+') && !topicPrefix.contains('#') && !topicPrefix.endsWith('/'))
        client.setCallback(this)
    }

    @Scheduled(fixedDelayString = "\${app.mqtt.reconnect-delay-ms:5000}")
    fun conectar() {
        if (client.isConnected) return
        try {
            client.connect(options)
            client.subscribe("$topicPrefix/+/presenca", 1)
            logger.info("Conectado ao broker MQTT; inscrito em {}/+/presenca", topicPrefix)
        } catch (exception: Exception) {
            logger.warn("Nao foi possivel conectar ou assinar o broker MQTT: {}", exception.message)
            if (client.isConnected) client.disconnectForcibly()
        }
    }

    override fun messageArrived(topic: String, message: MqttMessage) {
        if (message.isRetained) {
            logger.warn("Mensagem MQTT retida ignorada no topico {}", topic)
            return
        }
        val prefix = "$topicPrefix/"
        val roomPart = topic.removePrefix(prefix).removeSuffix("/presenca")
        val salaId = roomPart.toLongOrNull()
        val payload = String(message.payload, StandardCharsets.UTF_8).trim()
        if (!topic.startsWith(prefix) || topic != "$prefix$roomPart/presenca" || salaId == null || salaId <= 0 || payload !in setOf("0", "1")) {
            logger.warn("Mensagem MQTT invalida no topico {}", topic)
            return
        }
        try {
            service.registrarSinal(salaId, payload == "1")
        } catch (exception: NoSuchElementException) {
            logger.warn("Mensagem MQTT ignorada: {}", exception.message)
        }
    }

    override fun connectionLost(cause: Throwable?) {
        logger.warn("Conexao MQTT perdida: {}", cause?.message)
    }

    override fun deliveryComplete(token: IMqttDeliveryToken?) = Unit

    @PreDestroy
    fun fechar() {
        if (client.isConnected) client.disconnect()
        client.close()
    }
}