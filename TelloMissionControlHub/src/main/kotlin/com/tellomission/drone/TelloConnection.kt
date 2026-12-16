
package com.tellomission.drone

import com.tellomission.config.TelloConfig
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

class TelloConnection(
    private val ip: String = TelloConfig.REAL_DRONE_IP
) {

    private val telloIP = InetAddress.getByName(ip)
    private val telloPort = TelloConfig.COMMAND_PORT

    fun detectDrone(): Boolean {

        return try {

            DatagramSocket().use { socket ->

                // Tiempo máximo de espera de respuesta.
                socket.soTimeout = TelloConfig.DRONE_DETECTION_TIMEOUT_MILLIS

                // Activar el modo SDK del Tello.
                val message = TelloConfig.SDK_ACTIVATION_COMMAND.toByteArray()

                val packet = DatagramPacket(
                    message,
                    message.size,
                    telloIP,
                    telloPort
                )

                println("Enviando comando de detección al Tello...")

                socket.send(packet)

                // Esperar respuesta.
                val buffer = ByteArray(1024)

                val response = DatagramPacket(
                    buffer,
                    buffer.size
                )

                socket.receive(response)

                val result = String(
                    response.data,
                    0,
                    response.length
                ).trim()

                // Comprobar que responde el dispositivo esperado.
                val validSource =
                    response.address == telloIP &&
                            response.port == telloPort

                val detected = validSource && result == "ok"

                if (detected) {
                    println("DJI Tello detectado correctamente.")
                } else {
                    println("Respuesta no válida del dispositivo: $result")
                }

                detected
            }

        } catch (e: SocketTimeoutException) {

            println("No se ha recibido respuesta del Tello.")
            false

        } catch (e: Exception) {

            println("Error de conexión: ${e.message}")
            false
        }
    }
}
