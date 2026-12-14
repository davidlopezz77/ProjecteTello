
package com.tellomission.queue

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

class FlightControlManager(
    private val flightQueueManager: FlightQueueManager,
    private val onPilotGranted: suspend (String, String) -> Unit = { _, _ -> }
) {

    private val mutex = Mutex()

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default
    )

    private var activePilot: String? = null
    private var activeToken: String? = null
    private var timeoutJob: Job? = null

    suspend fun requestControl(clientId: String): String? {
        return mutex.withLock {
            if (clientId.isBlank()) {
                return@withLock null
            }

            // Evitar solicitudes duplicadas del piloto activo.
            if (activePilot == clientId) {
                println("$clientId ya tiene el control del dron.")
                return@withLock activeToken
            }

            // Si ya está esperando, no volver a añadirlo.
            if (flightQueueManager.getWaitingClients().contains(clientId)) {
                println("$clientId ya está en la cola.")
                return@withLock null
            }

            if (activePilot != null) {
                flightQueueManager.enqueue(clientId)
                println("$clientId queda esperando su turno.")
                return@withLock null
            }

            createSession(clientId)
        }
    }

    private fun createSession(clientId: String): String {
        val token = UUID.randomUUID().toString()

        activePilot = clientId
        activeToken = token

        println("Control concedido a $clientId.")
        println("La sesión finalizará en 60 segundos.")

        timeoutJob = scope.launch {
            delay(60_000)
            expireSession(token)
        }

        return token
    }

    suspend fun isAuthorized(token: String): Boolean {
        return mutex.withLock {
            activeToken == token
        }
    }

    suspend fun releaseControl(token: String): Boolean {
        var nextPilot: Pair<String, String>? = null

        val released = mutex.withLock {
            if (activeToken != token) {
                return@withLock false
            }

            timeoutJob?.cancel()
            timeoutJob = null

            println("Control de vuelo liberado.")

            activePilot = null
            activeToken = null

            // Conceder el control al siguiente antes de liberar el Mutex.
            nextPilot = grantNextPilotLocked()

            true
        }

        nextPilot?.let {
            onPilotGranted(it.first, it.second)
        }

        return released
    }

    private suspend fun expireSession(token: String) {
        var nextPilot: Pair<String, String>? = null

        mutex.withLock {
            if (activeToken != token) {
                return
            }

            println("Tiempo agotado. Sesión de vuelo finalizada.")

            activePilot = null
            activeToken = null
            timeoutJob = null

            nextPilot = grantNextPilotLocked()
        }

        nextPilot?.let {
            onPilotGranted(it.first, it.second)
        }
    }

    // Debe llamarse siempre con el Mutex adquirido.
    private suspend fun grantNextPilotLocked(): Pair<String, String>? {
        val clientId = flightQueueManager.tryNextPilot()
            ?: return null

        val token = createSession(clientId)

        return clientId to token
    }

    suspend fun getActivePilot(): String? {
        return mutex.withLock {
            activePilot
        }
    }

    fun stop() {
        timeoutJob?.cancel()
        scope.cancel()
        println("Gestor de control de vuelo detenido.")
    }
}
