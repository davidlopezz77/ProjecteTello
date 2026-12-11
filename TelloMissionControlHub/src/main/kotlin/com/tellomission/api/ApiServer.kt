package com.tellomission.api

import com.tellomission.queue.FlightControlManager
import com.tellomission.queue.FlightQueueManager
import com.tellomission.server.CommandHistoryManager
import com.tellomission.server.TelemetryManager
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress

class ApiServer(
    private val queueManager: FlightQueueManager,
    private val controlManager: FlightControlManager,
    private val historyManager: CommandHistoryManager,
    private val telemetryManager: TelemetryManager,
    private val port: Int = 8080
) {

    private var server: HttpServer? = null

    fun start() {
        if (server != null) {
            println("El servidor API ya está iniciado.")
            return
        }

        server = HttpServer.create(InetSocketAddress(port), 0)

        server?.createContext(
            "/api/v1/queue",
            QueueEndpoint(queueManager, controlManager)
        )

        server?.createContext(
            "/api/v1/history",
            HistoryEndpoint(historyManager)
        )

        server?.createContext(
            "/api/v1/telemetry",
            TelemetryEndpoint(telemetryManager)
        )

        server?.start()

        println("Servidor API iniciado en http://localhost:$port")
    }

    fun stop() {
        server?.stop(0)
        server = null
        println("Servidor API detenido.")
    }
}