package com.tellomission.drone

import com.tellomission.model.CommandHistoryEntry
import com.tellomission.queue.FlightControlManager
import com.tellomission.server.CommandHistoryManager

class FlightCommandManager(
    private val udpClient: TelloUdpClient,
    private val controlManager: FlightControlManager,
    private val historyManager: CommandHistoryManager
) {

    suspend fun executeCommand(
        command: String,
        token: String
    ): Boolean {

        if (!controlManager.isAuthorized(token)) {
            println("Orden rechazada: token no válido.")
            return false
        }

        val clientId = controlManager.getActivePilot()
            ?: return false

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

            historyManager.addEntry(
                CommandHistoryEntry(
                    clientId = clientId,
                    command = command,
                    successful = false
                )
            )

            return false
        }

        return try {

            println("Enviando comando al dron: $command")

            val response = udpClient.sendCommandAndReceiveResponse(command)

            val successful = response.equals("ok", ignoreCase = true)

            historyManager.addEntry(
                CommandHistoryEntry(
                    clientId = clientId,
                    command = command,
                    successful = successful
                )
            )

            if (successful) {
                println("El dron ha confirmado el comando: $command")
            } else {
                println("El dron ha rechazado el comando: $response")
            }

            successful

        } catch (e: Exception) {

            historyManager.addEntry(
                CommandHistoryEntry(
                    clientId = clientId,
                    command = command,
                    successful = false
                )
            )

            println("Error ejecutando el comando $command: ${e.message}")

            false
        }
    }
}