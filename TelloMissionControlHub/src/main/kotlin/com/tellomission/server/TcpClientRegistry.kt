
package com.tellomission.server

import com.tellomission.api.JsonConfig
import com.tellomission.model.TcpMessage
import kotlinx.serialization.encodeToString
import java.io.BufferedWriter
import java.util.concurrent.ConcurrentHashMap

class TcpClientRegistry {

    private val clients =
        ConcurrentHashMap<String, BufferedWriter>()

    // Registrar la conexión de un cliente.
    fun register(clientId: String, writer: BufferedWriter) {
        clients[clientId] = writer
        println("Conexión registrada para $clientId.")
    }

    // Eliminar solamente la conexión indicada.
    fun unregister(clientId: String, writer: BufferedWriter) {
        clients.remove(clientId, writer)
        println("Conexión eliminada para $clientId.")
    }

    // Enviar un mensaje a un cliente concreto.
    fun sendMessage(
        clientId: String,
        message: TcpMessage
    ): Boolean {

        val writer = clients[clientId] ?: return false

        return try {
            synchronized(writer) {
                writer.write(JsonConfig.json.encodeToString(message))
                writer.newLine()
                writer.flush()
            }

            true

        } catch (e: Exception) {
            println("Error enviando mensaje a $clientId: ${e.message}")
            unregister(clientId, writer)
            false
        }
    }

    // Comprobar si un cliente está conectado.
    fun isConnected(clientId: String): Boolean {
        return clients.containsKey(clientId)
    }
}
