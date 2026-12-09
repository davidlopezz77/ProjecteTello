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

class FlightControlManager {

    private val mutex = Mutex()

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default
    )

    private var activePilot: String? = null
    private var activeToken: String? = null
    private var timeoutJob: Job? = null

    suspend fun requestControl(clientId: String): String? {
        return mutex.withLock {
            if (activePilot != null) {
                println("El dron ya está siendo controlado por otro cliente.")
                return@withLock null
            }

            val token = UUID.randomUUID().toString()

            activePilot = clientId
            activeToken = token

            println("Control concedido a $clientId.")
            println("La sesión finalizará en 60 segundos.")

            timeoutJob = scope.launch {
                delay(60_000)
                expireSession(token)
            }

            token
        }
    }

    suspend fun isAuthorized(token: String): Boolean {
        return mutex.withLock {
            activeToken == token
        }
    }

    suspend fun releaseControl(token: String): Boolean {
        return mutex.withLock {
            if (activeToken != token) {
                return@withLock false
            }

            timeoutJob?.cancel()
            activePilot = null
            activeToken = null

            println("Control de vuelo liberado.")
            true
        }
    }

    private suspend fun expireSession(token: String) {
        mutex.withLock {
            if (activeToken == token) {
                println("Tiempo agotado. Sesión de vuelo finalizada.")

                activePilot = null
                activeToken = null
                timeoutJob = null
            }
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
