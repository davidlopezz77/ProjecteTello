package com.tellomission.server

import com.tellomission.api.JsonConfig
import com.tellomission.model.TcpMessage
import kotlinx.serialization.encodeToString
import java.io.BufferedWriter
import java.util.concurrent.ConcurrentHashMap

class TcpClientRegistry {

    private val clients =
        ConcurrentHashMap<String, BufferedWriter>()

    /**
     * Registra la conexión de un cliente.
     */
    fun register(
        clientId: String,
        writer: BufferedWriter
    ) {

        require(clientId.isNotBlank()) {
            "El identificador del cliente no puede estar vacío."
        }

        val previousWriter = clients.put(clientId, writer)

        if (previousWriter == null) {

            println("Conexión registrada para $clientId.")

        } else {

            println("Conexión actualizada para $clientId.")
        }
    }

    /**
     * Elimina solamente la conexión indicada.
     */
    fun unregister(
        clientId: String,
        writer: BufferedWriter
    ): Boolean {

        val removed = clients.remove(clientId, writer)

        if (removed) {

            println("Conexión eliminada para $clientId.")

        } else {

            println(
                "No se ha eliminado la conexión de $clientId: ya no era la conexión registrada."
            )
        }

        return removed
    }

    /**
     * Envía un mensaje a un cliente concreto.
     */
    fun sendMessage(
        clientId: String,
        message: TcpMessage
    ): Boolean {

        val writer = clients[clientId]
            ?: return false

        return try {

            val json = JsonConfig.json.encodeToString(message)

            synchronized(writer) {

                writer.write(json)
                writer.newLine()
                writer.flush()
            }

            true

        } catch (e: Exception) {

            println(
                "Error enviando mensaje a $clientId: ${e.message}"
            )

            // Eliminamos únicamente la conexión que ha fallado.
            unregister(clientId, writer)

            false
        }
    }

    /**
     * Comprueba si un cliente está conectado.
     */
    fun isConnected(clientId: String): Boolean {

        return clients.containsKey(clientId)
    }
}
