package com.tellomission.api

import com.tellomission.queue.FlightControlManager
import com.tellomission.queue.FlightQueueManager
import com.tellomission.server.CommandHistoryManager
import com.tellomission.server.TelemetryManager
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class ApiServer(
    private val queueManager: FlightQueueManager,
    private val controlManager: FlightControlManager,
    private val historyManager: CommandHistoryManager,
    private val telemetryManager: TelemetryManager,
    private val port: Int = 8080
) {

    private var server: HttpServer? = null
    private var executor: ExecutorService? = null

    init {
        require(port in 1..65535) {
            "El puerto debe estar entre 1 y 65535."
        }
    }

    /**
     * Inicia el servidor HTTP y registra los endpoints.
     */
    @Synchronized
    fun start() {

        if (server != null) {
            println("El servidor API ya está iniciado.")
            return
        }

        val newServer = HttpServer.create(
            InetSocketAddress(port),
            0
        )

        val newExecutor = Executors.newFixedThreadPool(4)

        try {

            // Registramos los endpoints de la API.
            newServer.createContext(
                "/api/v1/queue",
                QueueEndpoint(queueManager, controlManager)
            )

            newServer.createContext(
                "/api/v1/history",
                HistoryEndpoint(historyManager)
            )

            newServer.createContext(
                "/api/v1/telemetry",
                TelemetryEndpoint(telemetryManager)
            )

            // Asignamos el pool de hilos.
            newServer.setExecutor(newExecutor)

            // Iniciamos el servidor.
            newServer.start()

            server = newServer
            executor = newExecutor

            println(
                "Servidor API iniciado en http://localhost:$port"
            )

            println("Endpoints disponibles:")
            println("GET http://localhost:$port/api/v1/queue")
            println("GET http://localhost:$port/api/v1/history")
            println("GET http://localhost:$port/api/v1/telemetry")

        } catch (e: Exception) {

            // Liberamos los recursos si el arranque falla.
            newServer.stop(0)
            newExecutor.shutdownNow()

            throw IllegalStateException(
                "No se pudo iniciar el servidor API: ${e.message}",
                e
            )
        }
    }

    /**
     * Detiene el servidor HTTP y libera sus recursos.
     */
    @Synchronized
    fun stop() {

        val currentServer = server
        val currentExecutor = executor

        server = null
        executor = null

        if (currentServer == null) {
            println("El servidor API no estaba iniciado.")
            return
        }

        try {

            currentServer.stop(0)

        } finally {

            currentExecutor?.shutdown()
        }

        println("Servidor API detenido.")
    }
}