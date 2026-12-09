package com.tellomission.drone

import com.tellomission.queue.FlightControlManager

class FlightCommandManager(
    private val udpClient: TelloUdpClient,
    private val controlManager: FlightControlManager
) {

    suspend fun executeCommand(
        command: String,
        token: String
    ): Boolean {

        if (!controlManager.isAuthorized(token)) {
            println("Orden rechazada: token no válido.")
            return false
        }

        val allowedCommands = setOf(
            "takeoff",
            "land",
            "stop",
            "up 20",
            "down 20",
            "left 20",
            "right 20",
            "forward 20",
            "back 20",
            "cw 90",
            "ccw 90"
        )

        if (command !in allowedCommands) {
            println("Orden rechazada: comando no permitido.")
            return false
        }

        udpClient.sendCommand(command)

        println("Orden enviada al dron: $command")

        return true
    }
}