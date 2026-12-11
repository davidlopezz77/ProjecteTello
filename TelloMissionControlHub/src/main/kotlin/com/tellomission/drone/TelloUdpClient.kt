
package com.tellomission.drone

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

class TelloUdpClient(
    private val droneIp: String = "192.168.10.1"
) {

    private val droneAddress = InetAddress.getByName(droneIp)

    private val commandPort = 8889
    private val telemetryPort = 8890

    private var commandSocket: DatagramSocket? = null
    private var telemetrySocket: DatagramSocket? = null

    fun open() {

        if (commandSocket != null) {
            return
        }

        commandSocket = DatagramSocket()
        telemetrySocket = DatagramSocket(telemetryPort)

        commandSocket?.soTimeout = 2000

        println("Conexión UDP preparada con $droneIp.")
    }

    fun sendCommand(command: String) {

        val socket = commandSocket
            ?: throw IllegalStateException("La conexión UDP no está abierta.")

        val data = command.toByteArray()

        val packet = DatagramPacket(
            data,
            data.size,
            droneAddress,
            commandPort
        )

        socket.send(packet)

        println("Comando enviado: $command a $droneIp:$commandPort")
    }

    fun receiveResponse(): String {

        val socket = commandSocket
            ?: throw IllegalStateException("La conexión UDP no está abierta.")

        val buffer = ByteArray(1024)
        val packet = DatagramPacket(buffer, buffer.size)

        socket.receive(packet)

        return String(packet.data, 0, packet.length).trim()
    }

    fun receiveTelemetry(): String {

        val socket = telemetrySocket
            ?: throw IllegalStateException("La conexión UDP no está abierta.")

        val buffer = ByteArray(1024)
        val packet = DatagramPacket(buffer, buffer.size)

        socket.receive(packet)

        return String(packet.data, 0, packet.length).trim()
    }

    fun close() {

        commandSocket?.close()
        telemetrySocket?.close()

        commandSocket = null
        telemetrySocket = null

        println("Conexión UDP cerrada.")
    }
}
