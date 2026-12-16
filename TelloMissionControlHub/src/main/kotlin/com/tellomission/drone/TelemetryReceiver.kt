package com.tellomission.drone

import com.tellomission.server.TelemetryManager
import com.tellomission.server.WatchdogManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TelemetryReceiver(
    private val udpClient: TelloUdpClient,
    private val parser: TelloTelemetryParser,
    private val telemetryManager: TelemetryManager,
    private val watchdogManager: WatchdogManager
) {

    private var receiverJob: Job? = null

    /**
     * Inicia la recepción continua de telemetría.
     */
    fun start(scope: CoroutineScope) {

        if (receiverJob?.isActive == true) {
            return
        }

        receiverJob = scope.launch(Dispatchers.IO) {

            while (isActive) {

                try {

                    val rawData = udpClient.receiveTelemetry()

                    val telemetry = parser.parse(rawData)

                    if (telemetry != null) {

                        println("Telemetría recibida: $rawData")
                        println("Telemetría procesada: $telemetry")

                        // Notificamos que la comunicación funciona.
                        watchdogManager.recordTelemetry()

                        // Publicamos los datos para los demás componentes.
                        telemetryManager.publish(telemetry)
                    }

                } catch (e: CancellationException) {

                    throw e

                } catch (e: Exception) {

                    if (isActive) {

                        println(
                            "Error recibiendo telemetría: ${e.message}"
                        )

                        // Evitamos un bucle rápido de errores.
                        delay(250)
                    }
                }
            }
        }
    }

    /**
     * Detiene la recepción de telemetría.
     */
    fun stop() {

        receiverJob?.cancel()
        receiverJob = null

        println("Receptor de telemetría detenido.")
    }
}