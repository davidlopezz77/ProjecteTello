package com.tellomission.server

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

class WatchdogManager(
    private val timeoutMillis: Long = 5000
) {

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO
    )

    private val lastTelemetryTime = AtomicLong(
        System.currentTimeMillis()
    )

    private var watchdogJob: Job? = null

    fun recordTelemetry() {
        lastTelemetryTime.set(System.currentTimeMillis())
    }

    fun start(onCommunicationLost: suspend () -> Unit) {
        if (watchdogJob?.isActive == true) {
            return
        }

        watchdogJob = scope.launch {
            while (true) {
                delay(1000)

                val elapsed = System.currentTimeMillis() -
                        lastTelemetryTime.get()

                if (elapsed > timeoutMillis) {
                    println("¡ALERTA! Se ha perdido la comunicación con el dron.")
                    println("Solicitando aterrizaje automático...")

                    onCommunicationLost()
                    break
                }
            }
        }
    }

    fun stop() {
        watchdogJob?.cancel()
        scope.cancel()
        println("Watchdog detenido.")
    }
}