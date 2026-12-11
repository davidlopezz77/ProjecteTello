
package com.tellomission.drone

import com.tellomission.server.TelemetryManager
import com.tellomission.server.WatchdogManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TelemetryReceiver(
    private val udpClient: TelloUdpClient,
    private val parser: TelloTelemetryParser,
    private val telemetryManager: TelemetryManager,
    private val watchdogManager: WatchdogManager
) {

    private var receiverJob: Job? = null

    fun start(scope: CoroutineScope) {
        if (receiverJob?.isActive == true) {
            return
        }

        receiverJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                try {
                    val rawData = udpClient.receiveTelemetry()
                    println("Telemetría recibida: $rawData")
                    val telemetry = parser.parse(rawData)

                    if (telemetry != null) {
                        println("Telemetría procesada: $telemetry")
                        watchdogManager.recordTelemetry()
                        telemetryManager.publish(telemetry)
                    }

                } catch (e: Exception) {
                    if (isActive) {
                        println("Error recibiendo telemetría: ${e.message}")
                    }
                }
            }
        }
    }

    fun stop() {
        receiverJob?.cancel()
        receiverJob = null
    }
}
