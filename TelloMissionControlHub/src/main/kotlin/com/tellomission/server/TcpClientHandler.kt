
package com.tellomission.server

import com.tellomission.api.JsonConfig
import com.tellomission.drone.FlightCommandManager
import com.tellomission.model.TcpMessage
import com.tellomission.queue.FlightControlManager
import com.tellomission.security.AuthenticationManager
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import javax.net.ssl.SSLSocket

class TcpClientHandler(
    private val authenticationManager: AuthenticationManager,
    private val clientRegistry: TcpClientRegistry,
    private val controlManager: FlightControlManager,
    private val flightCommandManager: FlightCommandManager
) {

    fun handle(clientSocket: SSLSocket) {

        clientSocket.use { socket ->

            val reader = BufferedReader(
                InputStreamReader(
                    socket.inputStream,
                    StandardCharsets.UTF_8
                )
            )

            val writer = BufferedWriter(
                OutputStreamWriter(
                    socket.outputStream,
                    StandardCharsets.UTF_8
                )
            )

            var authenticatedClientId: String? = null

            try {

                while (true) {

                    val message = reader.readLine() ?: break

                    // Procesamos cada mensaje recibido.
                    val result = try {

                        val request = JsonConfig.json.decodeFromString<TcpMessage>(
                            message
                        )

                        runBlocking {

                            processMessage(
                                request,
                                writer,
                                authenticatedClientId
                            )
                        }

                    } catch (e: Exception) {

                        println(
                            "Error procesando mensaje: ${e.message}"
                        )

                        // Un mensaje incorrecto no elimina la sesión.
                        Pair(
                            TcpMessage(type = "ERROR"),
                            authenticatedClientId
                        )
                    }

                    // Actualizamos el cliente autenticado.
                    authenticatedClientId = result.second

                    // Respondemos al cliente.
                    synchronized(writer) {

                        writer.write(
                            JsonConfig.json.encodeToString(result.first)
                        )

                        writer.newLine()
                        writer.flush()
                    }
                }

            } catch (e: Exception) {

                println(
                    "Conexión con cliente finalizada: ${e.message}"
                )

            } finally {

                authenticatedClientId?.let { clientId ->

                    // Eliminamos el registro del cliente.
                    try {

                        clientRegistry.unregister(
                            clientId,
                            writer
                        )

                    } catch (e: Exception) {

                        println(
                            "Error eliminando el registro de $clientId: ${e.message}"
                        )
                    }

                    // Gestionamos la desconexión del cliente.
                    try {

                        runBlocking {

                            try {

                                // Comprobamos si era el piloto activo.
                                val token = controlManager.getActiveToken(clientId)

                                if (token != null) {

                                    println(
                                        "El piloto $clientId se ha desconectado con el control activo."
                                    )

                                    // Intentamos aterrizar antes de liberar la sesión.
                                    try {

                                        println(
                                            "Intentando aterrizar el dron por desconexión del piloto..."
                                        )

                                        val landed = flightCommandManager.executeCommand(
                                            "land",
                                            token
                                        )

                                        if (landed) {

                                            println(
                                                "Aterrizaje solicitado correctamente."
                                            )

                                        } else {

                                            println(
                                                "No se ha podido confirmar el aterrizaje."
                                            )
                                        }

                                    } catch (e: Exception) {

                                        println(
                                            "Error intentando aterrizar el dron: ${e.message}"
                                        )
                                    }
                                }

                            } finally {

                                // Se ejecuta tanto si era piloto activo
                                // como si estaba esperando en la cola.
                                controlManager.disconnectClient(clientId)
                            }
                        }

                    } catch (e: Exception) {

                        println(
                            "Error gestionando la desconexión de $clientId: ${e.message}"
                        )
                    }
                }

                println("Cliente desconectado.")
            }
        }
    }

    private suspend fun processMessage(
        request: TcpMessage,
        writer: BufferedWriter,
        clientId: String?
    ): Pair<TcpMessage, String?> {

        return when (request.type.uppercase()) {

            // REGISTRO DE USUARIO
            "REGISTER" -> {

                val success = authenticationManager.register(
                    request.username ?: "",
                    request.password ?: ""
                )

                Pair(
                    TcpMessage(
                        type = if (success) {
                            "REGISTER_SUCCESS"
                        } else {
                            "REGISTER_FAILED"
                        }
                    ),
                    clientId
                )
            }

            // INICIO DE SESIÓN
            "LOGIN" -> {

                // No permitimos cambiar de cuenta en una misma conexión.
                if (clientId != null) {

                    Pair(
                        TcpMessage(type = "LOGIN_FAILED"),
                        clientId
                    )

                } else {

                    val username = request.username ?: ""
                    val password = request.password ?: ""

                    val success = authenticationManager.login(
                        username,
                        password
                    )

                    if (success) {

                        clientRegistry.register(
                            username,
                            writer
                        )

                        println("Cliente autenticado: $username")

                        Pair(
                            TcpMessage(type = "LOGIN_SUCCESS"),
                            username
                        )

                    } else {

                        Pair(
                            TcpMessage(type = "LOGIN_FAILED"),
                            null
                        )
                    }
                }
            }

            // SOLICITUD DE CONTROL
            "REQUEST_CONTROL" -> {

                if (clientId == null) {

                    Pair(
                        TcpMessage(type = "AUTH_REQUIRED"),
                        null
                    )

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

            // EJECUCIÓN DE COMANDOS
            "COMMAND" -> {

                if (clientId == null) {

                    Pair(
                        TcpMessage(type = "AUTH_REQUIRED"),
                        null
                    )

                } else if (
                    controlManager.getActivePilot() != clientId
                ) {

                    println(
                        "Orden rechazada: $clientId no tiene el control."
                    )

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
                            type = if (success) {
                                "COMMAND_ACCEPTED"
                            } else {
                                "COMMAND_REJECTED"
                            }
                        ),
                        clientId
                    )
                }
            }

            // LIBERACIÓN DEL CONTROL
            "RELEASE_CONTROL" -> {

                if (clientId == null) {

                    Pair(
                        TcpMessage(type = "AUTH_REQUIRED"),
                        null
                    )

                } else if (
                    controlManager.getActivePilot() != clientId
                ) {

                    println(
                        "Liberación rechazada: $clientId no tiene el control."
                    )

                    Pair(
                        TcpMessage(type = "RELEASE_REJECTED"),
                        clientId
                    )

                } else {

                    val token = request.token ?: ""

                    val released = controlManager.releaseControl(token)

                    Pair(
                        TcpMessage(
                            type = if (released) {
                                "CONTROL_RELEASED"
                            } else {
                                "RELEASE_REJECTED"
                            }
                        ),
                        clientId
                    )
                }
            }

            // MENSAJE DESCONOCIDO
            else -> {

                Pair(
                    TcpMessage(type = "UNKNOWN_MESSAGE"),
                    clientId
                )
            }
        }
    }
}
