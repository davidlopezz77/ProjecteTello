package com.tellomission.queue

import kotlinx.coroutines.CancellationException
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

    @Volatile
    private var timeoutJob: Job? = null

    @Volatile
    private var stopped = false

    /**
     * Solicita el control del dron.
     */
    suspend fun requestControl(clientId: String): String? {

        return mutex.withLock {

            if (stopped || clientId.isBlank()) {
                return@withLock null
            }

            // Evitamos solicitudes duplicadas del piloto activo.
            if (activePilot == clientId) {

                println("$clientId ya tiene el control del dron.")

                return@withLock activeToken
            }

            // Evitamos introducir dos veces al mismo cliente en la cola.
            if (flightQueueManager.getWaitingClients().contains(clientId)) {

                println("$clientId ya está en la cola.")

                return@withLock null
            }

            // Si existe otro piloto, añadimos al cliente a la cola.
            if (activePilot != null) {

                flightQueueManager.enqueue(clientId)

                println("$clientId queda esperando su turno.")

                return@withLock null
            }

            // Si no hay piloto activo, concedemos el control.
            createSession(clientId)
        }
    }

    /**
     * Crea una nueva sesión de vuelo.
     */
    private fun createSession(clientId: String): String {

        val token = UUID.randomUUID().toString()

        activePilot = clientId
        activeToken = token

        println("Control concedido a $clientId.")
        println("La sesión finalizará en 60 segundos.")

        // Programamos la expiración automática.
        timeoutJob = scope.launch {

            delay(SESSION_TIMEOUT_MILLIS)

            expireSession(token)
        }

        return token
    }

    /**
     * Comprueba si el token pertenece a la sesión activa.
     */
    suspend fun isAuthorized(token: String): Boolean {

        return mutex.withLock {

            !stopped && activeToken == token
        }
    }

    /**
     * Libera el control y concede el turno al siguiente cliente.
     */
    suspend fun releaseControl(token: String): Boolean {

        var nextPilot: Pair<String, String>? = null

        val released = mutex.withLock {

            if (stopped || activeToken != token) {

                return@withLock false
            }

            // Cancelamos el temporizador de la sesión anterior.
            timeoutJob?.cancel()
            timeoutJob = null

            println("Control de vuelo liberado.")

            // Invalidamos la sesión anterior.
            activePilot = null
            activeToken = null

            // Buscamos al siguiente piloto.
            nextPilot = grantNextPilotLocked()

            true
        }

        // Notificamos al siguiente cliente fuera del Mutex.
        nextPilot?.let {

            notifyPilotGranted(it.first, it.second)
        }

        return released
    }

    /**
     * Finaliza automáticamente una sesión cuando pasan 60 segundos.
     */
    private suspend fun expireSession(token: String) {

        var nextPilot: Pair<String, String>? = null

        val expired = mutex.withLock {

            // Comprobamos que siga siendo la sesión correspondiente.
            if (stopped || activeToken != token) {

                return@withLock false
            }

            println("Tiempo agotado. Sesión de vuelo finalizada.")

            // Invalidamos el token anterior.
            activePilot = null
            activeToken = null
            timeoutJob = null

            // Concedemos el control al siguiente cliente.
            nextPilot = grantNextPilotLocked()

            true
        }

        if (expired) {

            nextPilot?.let {

                notifyPilotGranted(it.first, it.second)
            }
        }
    }

    /**
     * Concede el control al siguiente cliente de la cola.
     * Debe ejecutarse siempre con el Mutex adquirido.
     */
    private suspend fun grantNextPilotLocked(): Pair<String, String>? {

        if (stopped) {
            return null
        }

        val clientId = flightQueueManager.tryNextPilot()
            ?: return null

        val token = createSession(clientId)

        return clientId to token
    }

    /**
     * Envía la notificación de concesión del control.
     */
    private suspend fun notifyPilotGranted(
        clientId: String,
        token: String
    ) {

        try {

            onPilotGranted(clientId, token)

            println("Notificación de control enviada a $clientId.")

        } catch (e: CancellationException) {

            throw e

        } catch (e: Exception) {

            println(
                "Error notificando el control a $clientId: ${e.message}"
            )
        }
    }

    /**
     * Devuelve el identificador del piloto activo.
     */
    suspend fun getActivePilot(): String? {

        return mutex.withLock {

            activePilot
        }
    }

    /**
     * Detiene el gestor de control de vuelo.
     */
    fun stop() {

        if (stopped) {
            return
        }

        stopped = true

        timeoutJob?.cancel()
        timeoutJob = null

        scope.cancel()

        println("Gestor de control de vuelo detenido.")
    }

    private companion object {

        const val SESSION_TIMEOUT_MILLIS = 60_000L
    }
}