
package com.tellomission.server

import com.tellomission.api.JsonConfig
import com.tellomission.drone.FlightCommandManager
import com.tellomission.model.TcpMessage
import com.tellomission.queue.FlightControlManager
import com.tellomission.security.AuthenticationManager
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import javax.net.ssl.SSLSocket

class TcpClientHandler(
    private val authenticationManager: AuthenticationManager,
    private val clientRegistry: TcpClientRegistry,
    private val controlManager: FlightControlManager,
    private val flightCommandManager: FlightCommandManager
) {

    fun handle(clientSocket: SSLSocket) {
        clientSocket.use { socket ->

            val reader = socket.inputStream.bufferedReader()
            val writer = socket.outputStream.bufferedWriter()

            var authenticatedClientId: String? = null

            try {
                var message: String?

                while (reader.readLine().also { message = it } != null) {

                    val result = try {
                        val request = JsonConfig.json.decodeFromString<TcpMessage>(
                            message!!
                        )

                        runBlocking {
                            processMessage(
                                request,
                                writer,
                                authenticatedClientId
                            )
                        }

                    } catch (e: Exception) {
                        println("Error procesando mensaje: ${e.message}")

                        authenticatedClientId?.let {
                            clientRegistry.unregister(it, writer)
                        }

                        Pair(TcpMessage(type = "ERROR"), null)
                    }

                    authenticatedClientId = result.second

                    synchronized(writer) {
                        writer.write(JsonConfig.json.encodeToString(result.first))
                        writer.newLine()
                        writer.flush()
                    }
                }

            } catch (e: Exception) {
                println("Conexión con cliente finalizada: ${e.message}")

            } finally {
                authenticatedClientId?.let {
                    clientRegistry.unregister(it, writer)
                }

                println("Cliente desconectado.")
            }
        }
    }

    private suspend fun processMessage(
        request: TcpMessage,
        writer: java.io.BufferedWriter,
        clientId: String?
    ): Pair<TcpMessage, String?> {

        return when (request.type.uppercase()) {

            "REGISTER" -> {
                val success = authenticationManager.register(
                    request.username ?: "",
                    request.password ?: ""
                )

                Pair(
                    TcpMessage(
                        type = if (success) "REGISTER_SUCCESS"
                        else "REGISTER_FAILED"
                    ),
                    clientId
                )
            }

            "LOGIN" -> {
                val username = request.username ?: ""
                val password = request.password ?: ""

                val success = authenticationManager.login(username, password)

                if (success) {
                    clientRegistry.register(username, writer)

                    Pair(
                        TcpMessage(type = "LOGIN_SUCCESS"),
                        username
                    )
                } else {
                    Pair(
                        TcpMessage(type = "LOGIN_FAILED"),
                        clientId
                    )
                }
            }

            "REQUEST_CONTROL" -> {
                if (clientId == null) {
                    Pair(TcpMessage(type = "AUTH_REQUIRED"), null)
                } else {
                    val token = controlManager.requestControl(clientId)

                    if (token != null) {
                        Pair(
                            TcpMessage(
                                type = "PILOT_GRANTED",
                                token = token
                            ),
                            clientId
                        )
                    } else {
                        Pair(
                            TcpMessage(type = "WAITING_FOR_TURN"),
                            clientId
                        )
                    }
                }
            }

            "COMMAND" -> {
                if (clientId == null) {

                    Pair(
                        TcpMessage(type = "AUTH_REQUIRED"),
                        null
                    )

                } else if (controlManager.getActivePilot() != clientId) {

                    println("Orden rechazada: $clientId no tiene el control.")

                    Pair(
                        TcpMessage(type = "COMMAND_REJECTED"),
                        clientId
                    )

                } else {

                    val command = request.command ?: ""
                    val token = request.token ?: ""

                    val success = flightCommandManager.executeCommand(
                        command,
                        token
                    )

                    Pair(
                        TcpMessage(
                            type = if (success) "COMMAND_ACCEPTED"
                            else "COMMAND_REJECTED"
                        ),
                        clientId
                    )
                }
            }

            "RELEASE_CONTROL" -> {
                if (clientId == null) {

                    Pair(
                        TcpMessage(type = "AUTH_REQUIRED"),
                        null
                    )

                } else if (controlManager.getActivePilot() != clientId) {

                    println("Liberación rechazada: $clientId no tiene el control.")

                    Pair(
                        TcpMessage(type = "RELEASE_REJECTED"),
                        clientId
                    )

                } else {

                    val token = request.token ?: ""

                    val released = controlManager.releaseControl(token)

                    Pair(
                        TcpMessage(
                            type = if (released) "CONTROL_RELEASED"
                            else "RELEASE_REJECTED"
                        ),
                        clientId
                    )
                }
            }

            else -> Pair(
                TcpMessage(type = "UNKNOWN_MESSAGE"),
                clientId
            )
        }
    }
}
