
package com.tellomission.api

import com.tellomission.config.TelloConfig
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
    private val port: Int = TelloConfig.HTTP_SERVER_PORT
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
                TelloConfig.QUEUE_ENDPOINT,
                QueueEndpoint(queueManager, controlManager)
            )

            newServer.createContext(
                TelloConfig.HISTORY_ENDPOINT,
                HistoryEndpoint(historyManager)
            )

            newServer.createContext(
                TelloConfig.TELEMETRY_ENDPOINT,
                TelemetryEndpoint(telemetryManager)
            )

            // Asignamos el pool de hilos.
            newServer.setExecutor(newExecutor)

            // Iniciamos el servidor.
            newServer.start()

            server = newServer
            executor = newExecutor

            val baseUrl = "http://${TelloConfig.HTTP_HOST}:$port"

            println("Servidor API iniciado en $baseUrl")
            println("Endpoints disponibles:")
            println("GET $baseUrl${TelloConfig.QUEUE_ENDPOINT}")
            println("GET $baseUrl${TelloConfig.HISTORY_ENDPOINT}")
            println("GET $baseUrl${TelloConfig.TELEMETRY_ENDPOINT}")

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
