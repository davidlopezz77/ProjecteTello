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

            // Intentamos introducirlo primero en el canal.
            val result = queue.trySend(clientId)

            if (result.isSuccess) {

                // Solo lo registramos si el envío ha funcionado.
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
     */
    suspend fun nextPilot(): String {

        val clientId = queue.receive()

        mutex.withLock {
            waitingClients.remove(clientId)
        }

        println("Siguiente piloto: $clientId")

        return clientId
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