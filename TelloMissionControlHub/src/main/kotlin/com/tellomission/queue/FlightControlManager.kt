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
        val token = mutex.withLock {
            if (activePilot != null) {
                flightQueueManager.enqueue(clientId)
                println("$clientId queda esperando su turno.")
                return@withLock null
            }

            createSession(clientId)
        }

        return token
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
        val released = mutex.withLock {
            if (activeToken != token) {
                return@withLock false
            }

            timeoutJob?.cancel()
            timeoutJob = null
            activePilot = null
            activeToken = null

            println("Control de vuelo liberado.")
            true
        }

        if (released) {
            grantNextPilot()
        }

        return released
    }

    private suspend fun expireSession(token: String) {
        val expired = mutex.withLock {
            if (activeToken != token) {
                return@withLock false
            }

            println("Tiempo agotado. Sesión de vuelo finalizada.")

            activePilot = null
            activeToken = null
            timeoutJob = null

            true
        }

        if (expired) {
            grantNextPilot()
        }
    }

    private suspend fun grantNextPilot() {
        val nextPilot = mutex.withLock {
            if (activePilot != null) {
                return@withLock null
            }

            val clientId = flightQueueManager.tryNextPilot()
                ?: return@withLock null

            val token = createSession(clientId)

            clientId to token
        }

        if (nextPilot != null) {
            onPilotGranted(nextPilot.first, nextPilot.second)
        }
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