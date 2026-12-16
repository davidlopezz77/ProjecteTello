
package com.tellomission.drone

import com.tellomission.model.CommandHistoryEntry
import com.tellomission.queue.FlightControlManager
import com.tellomission.server.CommandHistoryManager
import kotlinx.coroutines.CancellationException

class FlightCommandManager(
    private val udpClient: TelloUdpClient,
    private val controlManager: FlightControlManager,
    private val historyManager: CommandHistoryManager
) {

    suspend fun executeCommand(
        command: String,
        token: String
    ): Boolean {

        return controlManager.executeIfAuthorized(token) { clientId ->

            // Comprobamos que el comando esté permitido.
            if (command !in ALLOWED_COMMANDS) {

                println("Orden rechazada: comando no permitido.")

                registerHistory(clientId, command, false)

                return@executeIfAuthorized false
            }

            try {

                println("Enviando comando al dron: $command")

                // Enviamos el comando y esperamos su respuesta.
                val response = udpClient.sendCommandAndReceiveResponse(command)

                val successful = response.equals(
                    "ok",
                    ignoreCase = true
                )

                // Registramos el resultado.
                registerHistory(clientId, command, successful)

                if (successful) {

                    println("El dron ha confirmado el comando: $command")

                } else {

                    println("El dron ha rechazado el comando: $response")
                }

                successful

            } catch (e: CancellationException) {

                // Nunca debemos ocultar la cancelación de una corrutina.
                throw e

            } catch (e: Exception) {

                // Registramos el fallo de comunicación.
                registerHistory(clientId, command, false)

                println(
                    "Error ejecutando el comando $command: ${e.message}"
                )

                false
            }
        }
    }

    private fun registerHistory(
        clientId: String,
        command: String,
        successful: Boolean
    ) {

        historyManager.addEntry(
            CommandHistoryEntry(
                clientId = clientId,
                command = command,
                successful = successful
            )
        )
    }

    private companion object {

        val ALLOWED_COMMANDS = setOf(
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
    }
}
