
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

        try {
            DatagramSocket().use { socket ->

                socket.soTimeout = 2000

                val message = "command".toByteArray()

                val packet = DatagramPacket(
                    message,
                    message.size,
                    telloIP,
                    telloPort
                )

                socket.send(packet)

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

                return result == "ok"
            }

        } catch (e: SocketTimeoutException) {
            println("No se ha recibido respuesta del Tello.")
            return false

        } catch (e: Exception) {
            println("Error de conexión: ${e.message}")
            return false
        }
    }
}
