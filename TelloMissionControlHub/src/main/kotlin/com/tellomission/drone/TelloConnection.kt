package com.tellomission.drone

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

class TelloConnection(
    private val ip: String = "192.168.10.1"
) {

    private val telloIP = InetAddress.getByName(ip)
    private val telloPort = 8889

    fun detectDrone(): Boolean {

        return try {

            DatagramSocket().use { socket ->

                // Tiempo máximo de espera de respuesta.
                socket.soTimeout = 2000

                // Activar el modo SDK del Tello.
                val message = "command".toByteArray()

                val packet = DatagramPacket(
                    message,
                    message.size,
                    telloIP,
                    telloPort
                )

                socket.send(packet)

                println("Enviando comando de detección al Tello...")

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