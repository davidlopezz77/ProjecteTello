package com.tellomission

import com.tellomission.api.ApiServer
import com.tellomission.drone.DroneManager
import com.tellomission.model.TcpMessage
import com.tellomission.queue.FlightControlManager
import com.tellomission.queue.FlightQueueManager
import com.tellomission.security.AuthenticationManager
import com.tellomission.security.SslContextProvider
import com.tellomission.server.CommandHistoryManager
import com.tellomission.server.TelemetryManager
import com.tellomission.server.TcpClientHandler
import com.tellomission.server.TcpClientRegistry
import com.tellomission.server.TcpServer
import java.io.File
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread

fun main() {
    println("======================================")
    println("       TELLO MISSION CONTROL HUB")
    println("======================================")

    val droneManager = DroneManager()
    val queueManager = FlightQueueManager()
    val clientRegistry = TcpClientRegistry()

    val controlManager = FlightControlManager(queueManager) { clientId, token ->
        clientRegistry.sendMessage(
            clientId,
            TcpMessage(type = "PILOT_GRANTED", token = token)
        )
    }

    val historyManager = CommandHistoryManager()
    val telemetryManager = TelemetryManager()

    val apiServer = ApiServer(
        queueManager,
        controlManager,
        historyManager,
        telemetryManager
    )

    // Configuración TLS
    val password = System.getenv("TELLO_KEYSTORE_PASSWORD")
        ?: error("No se ha configurado TELLO_KEYSTORE_PASSWORD")

    val sslContext = SslContextProvider(
        File("certificates/tello-server.p12"),
        password.toCharArray()
    ).createContext()

    // Servidor TCP seguro
    val tcpServer = TcpServer(sslContext)

    val authenticationManager = AuthenticationManager()

    val clientHandler = TcpClientHandler(
        authenticationManager,
        clientRegistry,
        controlManager
    )

    val shutdownLatch = CountDownLatch(1)

    Runtime.getRuntime().addShutdownHook(Thread {
        println("\nCerrando servidor...")

        apiServer.stop()
        tcpServer.stop()
        queueManager.close()
        controlManager.stop()
        droneManager.stop()

        println("Servidor detenido.")
        shutdownLatch.countDown()
    })

    val mode = droneManager.initialize()

    apiServer.start()

    // El servidor TCP se ejecuta en un hilo independiente
    thread(name = "TCP-Server", isDaemon = true) {
        tcpServer.start { clientSocket ->
            clientHandler.handle(clientSocket)
        }
    }

    println("--------------------------------------")
    println("Modo de funcionamiento: $mode")
    println("Servidor en funcionamiento.")
    println("API disponible en http://localhost:8080")
    println("TCP seguro disponible en puerto 9090")
    println("--------------------------------------")

    shutdownLatch.await()
}