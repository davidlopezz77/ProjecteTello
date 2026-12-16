
package com.tellomission.server

import com.tellomission.config.TelloConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

class WatchdogManager(
    private val timeoutMillis: Long = TelloConfig.WATCHDOG_TIMEOUT_MILLIS
) {

    init {
        require(timeoutMillis > 0) {
            "El tiempo de espera debe ser superior a 0."
        }
    }

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO
    )

    private val timeoutNanos =
        TimeUnit.MILLISECONDS.toNanos(timeoutMillis)

    private val lastTelemetryTime = AtomicLong(NO_TELEMETRY)

    private val communicationLost = AtomicBoolean(false)

    @Volatile
    private var watchdogJob: Job? = null

    @Volatile
    private var stopped = false

    /**
     * Registra la recepción de una telemetría válida.
     */
    fun recordTelemetry() {

        if (stopped) {
            return
        }

        lastTelemetryTime.set(System.nanoTime())

        if (communicationLost.compareAndSet(true, false)) {
            println("Comunicación con el dron recuperada.")
        }
    }

    /**
     * Inicia la supervisión de la comunicación.
     */
    @Synchronized
    fun start(onCommunicationLost: suspend () -> Unit) {

        if (stopped) {
            println("No se puede iniciar un watchdog detenido.")
            return
        }

        if (watchdogJob?.isActive == true) {
            println("El watchdog ya está en ejecución.")
            return
        }

        watchdogJob = scope.launch {

            while (true) {

                delay(TelloConfig.WATCHDOG_CHECK_INTERVAL_MILLIS)

                if (stopped) {
                    break
                }

                val lastTime = lastTelemetryTime.get()

                // Todavía no hemos recibido ninguna telemetría.
                if (lastTime == NO_TELEMETRY) {
                    continue
                }

                val elapsed = System.nanoTime() - lastTime

                if (
                    elapsed > timeoutNanos &&
                    communicationLost.compareAndSet(false, true)
                ) {

                    // Comprobamos que no haya llegado telemetría
                    // justo antes de activar la alerta.
                    val latestTime = lastTelemetryTime.get()
                    val currentTime = System.nanoTime()

                    if (
                        latestTime != NO_TELEMETRY &&
                        currentTime - latestTime <= timeoutNanos
                    ) {
                        communicationLost.set(false)
                        continue
                    }

                    println(
                        "¡ALERTA! Se ha perdido la comunicación con el dron."
                    )

                    println("Solicitando aterrizaje automático...")

                    try {

                        onCommunicationLost()

                    } catch (e: CancellationException) {

                        throw e

                    } catch (e: Exception) {

                        println(
                            "Error durante el aterrizaje de emergencia: ${e.message}"
                        )
                    }
                }
            }
        }
    }

    /**
     * Detiene el watchdog.
     */
    @Synchronized
    fun stop() {

        if (stopped) {
            return
        }

        stopped = true

        watchdogJob?.cancel()
        watchdogJob = null

        scope.cancel()

        println("Watchdog detenido.")
    }

    private companion object {
        const val NO_TELEMETRY = Long.MIN_VALUE
    }
}
