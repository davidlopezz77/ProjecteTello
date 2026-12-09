
package com.tellomission.queue

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class FlightQueueManager {

    private val queue = Channel<String>(Channel.UNLIMITED)

    private val mutex = Mutex()

    private val waitingClients = mutableListOf<String>()

    // Añadir un cliente a la cola
    suspend fun enqueue(clientId: String) {

        mutex.withLock {

            if (clientId.isBlank()) {
                return
            }

            if (waitingClients.contains(clientId)) {
                return
            }

            waitingClients.add(clientId)

            queue.send(clientId)

            println("Cliente $clientId añadido a la cola.")
        }
    }

    // Obtener el siguiente cliente
    suspend fun nextPilot(): String {

        val clientId = queue.receive()

        mutex.withLock {
            waitingClients.remove(clientId)
        }

        println("Siguiente piloto: $clientId")

        return clientId
    }

    // Consultar los clientes en espera
    suspend fun getWaitingClients(): List<String> {

        return mutex.withLock {
            waitingClients.toList()
        }
    }

    // Cerrar la cola
    fun close() {
        queue.close()
        println("Cola de vuelos cerrada.")
    }
}
