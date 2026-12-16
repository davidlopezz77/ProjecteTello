
package com.tellomission.simulation

import com.tellomission.config.TelloConfig
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlin.concurrent.thread

object TelloSimulator {

    private const val PORT = TelloConfig.COMMAND_PORT
    private const val TELEMETRY_PORT = TelloConfig.TELEMETRY_PORT

    @Volatile
    private var flying = false

    @Volatile
    private var telemetryEnabled = true

    @Volatile
    private var clientAddress: InetAddress? = null

    @Volatile
    private var running = true

    @JvmStatic
    fun main(args: Array<String>) {

        val socket = DatagramSocket(PORT)

        println("================================")
        println("       TELLO SIMULATOR")
        println("================================")
        println("Simulador UDP iniciado.")
        println("Puerto de comandos: $PORT")
        println("Puerto de telemetria: $TELEMETRY_PORT")

        // Hilo encargado de enviar telemetria
        thread(isDaemon = true) {

            while (running) {

                try {
                    val address = clientAddress

                    if (address != null && telemetryEnabled) {

                        val telemetry = if (flying) {
                            "bat:100;h:100;tof:10;vgx:0;vgy:0;vgz:0;templ:60;temph:65"
                        } else {
                            "bat:100;h:0;tof:0;vgx:0;vgy:0;vgz:0;templ:60;temph:65"
                        }

                        val data = telemetry.toByteArray()

                        val packet = DatagramPacket(
                            data,
                            data.size,
                            address,
                            TELEMETRY_PORT
                        )

                        socket.send(packet)
                    }

                    Thread.sleep(TelloConfig.TELEMETRY_INTERVAL_MILLIS)

                } catch (e: Exception) {
                    if (running) {
                        println("Error de telemetria: ${e.message}")
                    }
                }
            }
        }

        // Recepcion de comandos UDP
        try {
            while (running) {

                val buffer = ByteArray(1024)

                val packet = DatagramPacket(
                    buffer,
                    buffer.size
                )

                socket.receive(packet)

                clientAddress = packet.address

                val command = String(
                    packet.data,
                    0,
                    packet.length
                ).trim()

                println("Comando recibido: $command")

                val response = when (command) {

                    "command" -> "ok"

                    "takeoff" -> {
                        flying = true
                        "ok"
                    }

                    "land" -> {
                        flying = false
                        "ok"
                    }

                    "stop", "emergency" -> {
                        flying = false
                        "ok"
                    }

                    "battery?" -> "100"

                    "speed?" -> "50"

                    "streamon", "streamoff" -> "ok"

                    // Comandos de prueba del watchdog
                    "telemetryoff" -> {
                        telemetryEnabled = false
                        println("Telemetria desactivada.")
                        "ok"
                    }

                    "telemetryon" -> {
                        telemetryEnabled = true
                        println("Telemetria reactivada.")
                        "ok"
                    }

                    else -> "error"
                }

                val responseData = response.toByteArray()

                val responsePacket = DatagramPacket(
                    responseData,
                    responseData.size,
                    packet.address,
                    packet.port
                )

                socket.send(responsePacket)

                println("Respuesta enviada: $response")
            }

        } catch (e: Exception) {
            if (running) {
                println("Error en el simulador: ${e.message}")
            }
        } finally {
            running = false
            socket.close()
            println("Simulador detenido.")
        }
    }
}
