
package com.tellomission.queue

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class FlightQueueManager {

    private val queue = Channel<String>(Channel.UNLIMITED)

    private val mutex = Mutex()
    private val waitingClients = mutableListOf<String>()

    @Volatile
    private var closed = false

    /**
     * Añade un cliente a la cola de espera.
     */
    suspend fun enqueue(clientId: String) {

        if (clientId.isBlank()) {
            return
        }

        mutex.withLock {

            if (closed) {
                println("No se puede añadir el cliente: la cola está cerrada.")
                return@withLock
            }

            // Evitamos clientes duplicados.
            if (waitingClients.contains(clientId)) {
                println("$clientId ya está en la cola.")
                return@withLock
            }

            val result = queue.trySend(clientId)

            if (result.isSuccess) {

                waitingClients.add(clientId)

                println("Cliente $clientId añadido a la cola.")

            } else {

                println(
                    "No se pudo añadir a $clientId: ${result.exceptionOrNull()?.message}"
                )
            }
        }
    }

    /**
     * Obtiene el siguiente cliente esperando.
     * Esta operación puede suspenderse mientras la cola esté vacía.
     * Devuelve null si el canal está cerrado.
     */
    suspend fun nextPilot(): String? {

        while (true) {

            val result = queue.receiveCatching()

            val clientId = result.getOrNull()
                ?: return null

            val isValid = mutex.withLock {

                waitingClients.remove(clientId)
            }

            // Si el cliente fue eliminado mientras esperaba,
            // descartamos su entrada y buscamos el siguiente.
            if (isValid) {

                println("Siguiente piloto: $clientId")

                return clientId
            }
        }
    }

    /**
     * Intenta obtener el siguiente cliente sin bloquear.
     */
    suspend fun tryNextPilot(): String? {

        return mutex.withLock {

            val result = queue.tryReceive()

            if (result.isSuccess) {

                val clientId = result.getOrThrow()

                waitingClients.remove(clientId)

                println("Siguiente piloto: $clientId")

                clientId

            } else {

                null
            }
        }
    }

    /**
     * Elimina un cliente de la cola de espera.
     */
    suspend fun removeClient(clientId: String): Boolean {

        return mutex.withLock {

            // Si no estaba esperando, no hay nada que eliminar.
            if (!waitingClients.remove(clientId)) {
                return@withLock false
            }

            // Vaciamos temporalmente el canal para retirar
            // al cliente desconectado sin alterar el orden FIFO.
            val remainingClients = mutableListOf<String>()

            while (true) {

                val result = queue.tryReceive()

                if (result.isSuccess) {

                    val queuedClient = result.getOrThrow()

                    if (
                        queuedClient != clientId &&
                        waitingClients.contains(queuedClient)
                    ) {
                        remainingClients.add(queuedClient)
                    }

                } else {

                    break
                }
            }

            // Reintroducimos los clientes restantes en el mismo orden.
            for (queuedClient in remainingClients) {

                val result = queue.trySend(queuedClient)

                if (result.isFailure) {
                    println("Error restaurando la cola FIFO.")
                    return@withLock false
                }
            }

            println("Cliente $clientId eliminado de la cola.")

            true
        }
    }

    /**
     * Devuelve una copia de los clientes que están esperando.
     */
    suspend fun getWaitingClients(): List<String> {

        return mutex.withLock {
            waitingClients.toList()
        }
    }

    /**
     * Cierra la cola e impide nuevas solicitudes.
     */
    fun close() {

        if (closed) {
            return
        }

        closed = true

        queue.close()

        println("Cola de vuelos cerrada.")
    }
}
