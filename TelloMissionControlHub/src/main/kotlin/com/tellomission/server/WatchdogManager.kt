package com.tellomission.server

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
    private val timeoutMillis: Long = 5000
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

    /**
     * Registra la recepción de una telemetría válida.
     */
    fun recordTelemetry() {

        lastTelemetryTime.set(System.nanoTime())

        if (communicationLost.compareAndSet(true, false)) {
            println("Comunicación con el dron recuperada.")
        }
    }

    /**
     * Inicia la supervisión de la comunicación.
     */
    fun start(onCommunicationLost: suspend () -> Unit) {

        if (watchdogJob?.isActive == true) {
            return
        }

        watchdogJob = scope.launch {

            while (true) {

                delay(1000)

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
    fun stop() {

        watchdogJob?.cancel()
        scope.cancel()

        println("Watchdog detenido.")
    }

    private companion object {
        const val NO_TELEMETRY = Long.MIN_VALUE
    }
}