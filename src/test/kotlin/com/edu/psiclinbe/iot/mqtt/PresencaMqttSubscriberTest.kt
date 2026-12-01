package com.edu.psiclinbe.iot.mqtt

import com.edu.psiclinbe.iot.service.PresencaSalaService
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito

class PresencaMqttSubscriberTest {
    private val service = Mockito.mock(PresencaSalaService::class.java)
    private val subscriber = PresencaMqttSubscriber(service, "tcp://localhost:1883", "psiclin/salas", "", "")

    @AfterEach
    fun fechar() = subscriber.fechar()

    @Test
    fun `encaminha apenas sinais validos e nao retidos`() {
        subscriber.messageArrived("psiclin/salas/12/presenca", MqttMessage("1".toByteArray()))
        subscriber.messageArrived("psiclin/salas/12/presenca", MqttMessage("0".toByteArray()))
        subscriber.messageArrived("psiclin/salas/12/presenca", MqttMessage("2".toByteArray()))
        subscriber.messageArrived("psiclin/salas/abc/presenca", MqttMessage("1".toByteArray()))
        subscriber.messageArrived("psiclin/salas/0/presenca", MqttMessage("1".toByteArray()))
        subscriber.messageArrived("outro/salas/12/presenca", MqttMessage("1".toByteArray()))
        subscriber.messageArrived("psiclin/salas/12/presenca", MqttMessage("1".toByteArray()).apply { isRetained = true })

        Mockito.verify(service).registrarSinal(12, true)
        Mockito.verify(service).registrarSinal(12, false)
        Mockito.verifyNoMoreInteractions(service)
    }
}