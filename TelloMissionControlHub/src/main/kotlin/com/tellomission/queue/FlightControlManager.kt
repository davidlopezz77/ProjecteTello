
package com.tellomission.queue

import com.tellomission.config.TelloConfig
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
    private val onPilotGranted: suspend (String, String) -> Boolean = { _, _ -> true }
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
        println("La sesión finalizará en ${TelloConfig.SESSION_TIMEOUT_MILLIS / 1000} segundos.")

        // Programamos la expiración automática.
        timeoutJob = scope.launch {

            delay(TelloConfig.SESSION_TIMEOUT_MILLIS)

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
     * Devuelve el token del piloto activo.
     * Solo lo devuelve si coincide el identificador del cliente.
     */
    suspend fun getActiveToken(clientId: String): String? {

        return mutex.withLock {

            if (activePilot == clientId) {
                activeToken
            } else {
                null
            }
        }
    }

    /**
     * Ejecuta una operación únicamente si el cliente
     * mantiene el control del dron.
     *
     * La autorización y la operación se realizan bajo
     * el mismo Mutex para evitar cambios de piloto
     * durante la ejecución del comando.
     */
    suspend fun executeIfAuthorized(
        token: String,
        action: suspend (String) -> Boolean
    ): Boolean {

        mutex.lock()

        try {

            if (stopped || activeToken != token) {

                println("Operación rechazada: sesión no autorizada.")

                return false
            }

            val clientId = activePilot
                ?: return false

            return action(clientId)

        } finally {

            mutex.unlock()
        }
    }

    /**
     * Libera el control y concede el turno al siguiente cliente.
     */
    suspend fun releaseControl(token: String): Boolean {

        val outcome = mutex.withLock {

            if (stopped || activeToken != token) {
                return@withLock false to null
            }

            // Cancelamos el temporizador de la sesión anterior.
            timeoutJob?.cancel()
            timeoutJob = null

            println("Control de vuelo liberado.")

            // Invalidamos la sesión anterior.
            activePilot = null
            activeToken = null

            // Buscamos al siguiente piloto.
            true to grantNextPilotLocked()
        }

        if (!outcome.first) {
            return false
        }

        // Notificamos fuera del Mutex.
        notifyAndRecover(outcome.second)

        return true
    }

    /**
     * Gestiona la desconexión de un cliente.
     *
     * Si estaba esperando, lo elimina de la cola.
     * Si tenía el control, invalida su sesión y
     * concede el turno al siguiente cliente.
     */
    suspend fun disconnectClient(clientId: String): Boolean {

        if (clientId.isBlank()) {
            return false
        }

        val nextPilot = mutex.withLock {

            // Eliminamos al cliente de la cola si estaba esperando.
            flightQueueManager.removeClient(clientId)

            // Si no era el piloto activo, no hay más trabajo.
            if (activePilot != clientId) {
                return@withLock null
            }

            println("El piloto $clientId se ha desconectado.")

            // Invalidamos su sesión.
            timeoutJob?.cancel()
            timeoutJob = null

            activePilot = null
            activeToken = null

            println("Sesión de $clientId finalizada por desconexión.")

            // Concedemos el control al siguiente cliente.
            grantNextPilotLocked()
        }

        // Notificamos fuera del Mutex.
        notifyAndRecover(nextPilot)

        return true
    }

    /**
     * Finaliza automáticamente una sesión cuando pasa el tiempo configurado.
     */
    private suspend fun expireSession(token: String) {

        val nextPilot = mutex.withLock {

            // Comprobamos que siga siendo la sesión correspondiente.
            if (stopped || activeToken != token) {
                return@withLock null
            }

            println("Tiempo agotado. Sesión de vuelo finalizada.")

            // Invalidamos el token anterior.
            activePilot = null
            activeToken = null
            timeoutJob = null

            // Concedemos el control al siguiente cliente.
            grantNextPilotLocked()
        }

        notifyAndRecover(nextPilot)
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
     * Si el cliente ya no está conectado, invalida su sesión
     * y prueba con el siguiente de la cola.
     */
    private suspend fun notifyAndRecover(
        initialPilot: Pair<String, String>?
    ) {

        var nextPilot = initialPilot

        while (nextPilot != null) {

            val (clientId, token) = nextPilot

            val delivered = try {

                onPilotGranted(clientId, token)

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                println(
                    "Error notificando el control a $clientId: ${e.message}"
                )

                false
            }

            if (delivered) {

                println("Notificación de control enviada a $clientId.")

                return
            }

            println(
                "No se pudo notificar a $clientId. Se buscará otro piloto."
            )

            // Comprobamos que esta sesión siga siendo la activa
            // antes de invalidarla.
            nextPilot = mutex.withLock {

                if (
                    activePilot != clientId ||
                    activeToken != token
                ) {
                    return@withLock null
                }

                timeoutJob?.cancel()
                timeoutJob = null

                activePilot = null
                activeToken = null

                grantNextPilotLocked()
            }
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
}
