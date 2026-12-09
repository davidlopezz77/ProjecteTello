package com.tellomission.drone

import com.tellomission.server.TelemetryManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TelemetryReceiver(
    private val udpClient: TelloUdpClient,
    private val parser: TelloTelemetryParser,
    private val telemetryManager: TelemetryManager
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
                    val telemetry = parser.parse(rawData)

                    if (telemetry != null) {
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