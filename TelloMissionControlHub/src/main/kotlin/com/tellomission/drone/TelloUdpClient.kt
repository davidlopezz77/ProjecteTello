package com.tellomission.drone

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

class TelloUdpClient(
    private val droneIp: String = "192.168.10.1",
    private val responseTimeoutMillis: Int = 10_000
) {

    private val droneAddress = InetAddress.getByName(droneIp)

    private val commandPort = 8889
    private val telemetryPort = 8890

    @Volatile
    private var commandSocket: DatagramSocket? = null

    @Volatile
    private var telemetrySocket: DatagramSocket? = null

    // Evita que varios hilos interfieran en las respuestas UDP.
    private val commandLock = Any()

    fun open() {

        synchronized(commandLock) {

            if (commandSocket != null && telemetrySocket != null) {
                return
            }

            val newCommandSocket = DatagramSocket()

            try {
                val newTelemetrySocket = DatagramSocket(telemetryPort)

                newCommandSocket.soTimeout = responseTimeoutMillis

                commandSocket = newCommandSocket
                telemetrySocket = newTelemetrySocket

                println("Conexión UDP preparada con $droneIp.")
                println("Puerto de comandos: $commandPort")
                println("Puerto de telemetría: $telemetryPort")

            } catch (e: Exception) {
                newCommandSocket.close()
                throw e
            }
        }
    }

    // Enviar un comando sin esperar su respuesta.
    fun sendCommand(command: String) {

        synchronized(commandLock) {
            sendCommandInternal(command)
        }
    }

    // Enviar un comando y esperar su respuesta de forma coordinada.
    fun sendCommandAndReceiveResponse(command: String): String {

        synchronized(commandLock) {

            sendCommandInternal(command)

            return receiveResponseInternal()
        }
    }

    // Recibir una respuesta pendiente.
    fun receiveResponse(): String {

        synchronized(commandLock) {
            return receiveResponseInternal()
        }
    }

    private fun sendCommandInternal(command: String) {

        val socket = commandSocket
            ?: throw IllegalStateException("La conexión UDP no está abierta.")

        check(!socket.isClosed) {
            "El socket de comandos está cerrado."
        }

        val data = command.toByteArray(Charsets.UTF_8)

        val packet = DatagramPacket(
            data,
            data.size,
            droneAddress,
            commandPort
        )

        socket.send(packet)

        println("Comando enviado: $command a $droneIp:$commandPort")
    }

    private fun receiveResponseInternal(): String {

        val socket = commandSocket
            ?: throw IllegalStateException("La conexión UDP no está abierta.")

        check(!socket.isClosed) {
            "El socket de comandos está cerrado."
        }

        val deadline = System.nanoTime() +
                responseTimeoutMillis * 1_000_000L

        while (true) {

            val remainingNanos = deadline - System.nanoTime()

            if (remainingNanos <= 0) {
                throw SocketTimeoutException(
                    "Tiempo agotado esperando respuesta del dron."
                )
            }

            val remainingMillis = (
                    (remainingNanos + 999_999L) / 1_000_000L
                    ).coerceIn(1L, Int.MAX_VALUE.toLong()).toInt()

            socket.soTimeout = remainingMillis

            val buffer = ByteArray(1024)

            val packet = DatagramPacket(
                buffer,
                buffer.size
            )

            try {
                socket.receive(packet)

            } catch (e: SocketTimeoutException) {
                throw SocketTimeoutException(
                    "No se recibió respuesta del dron en " +
                            "$responseTimeoutMillis ms."
                )
            }

            // Comprobar el origen de la respuesta.
            val validSource =
                packet.address == droneAddress &&
                        packet.port == commandPort

            if (!validSource) {
                println(
                    "Respuesta UDP ignorada: origen no válido " +
                            "${packet.address.hostAddress}:${packet.port}"
                )
                continue
            }

            val response = String(
                packet.data,
                0,
                packet.length,
                Charsets.UTF_8
            ).trim()

            println("Respuesta recibida del dron: $response")

            return response
        }
    }

    // Recibir telemetría por el puerto 8890.
    fun receiveTelemetry(): String {

        val socket = telemetrySocket
            ?: throw IllegalStateException("El socket de telemetría no está abierto.")

        check(!socket.isClosed) {
            "El socket de telemetría está cerrado."
        }

        val buffer = ByteArray(1024)

        val packet = DatagramPacket(
            buffer,
            buffer.size
        )

        socket.receive(packet)

        return String(
            packet.data,
            0,
            packet.length,
            Charsets.UTF_8
        ).trim()
    }

    fun close() {

        synchronized(commandLock) {

            commandSocket?.close()
            telemetrySocket?.close()

            commandSocket = null
            telemetrySocket = null

            println("Conexión UDP cerrada.")
        }
    }
}