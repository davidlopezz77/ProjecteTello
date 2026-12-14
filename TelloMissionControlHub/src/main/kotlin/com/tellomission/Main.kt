package com.tellomission

import com.tellomission.api.ApiServer
import com.tellomission.drone.DroneManager
import com.tellomission.drone.FlightCommandManager
import com.tellomission.drone.TelemetryReceiver
import com.tellomission.drone.TelloTelemetryParser
import com.tellomission.drone.TelloUdpClient
import com.tellomission.model.DroneMode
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
import com.tellomission.server.WatchdogManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import java.io.File
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread

fun main() {

    println("======================================")
    println("       TELLO MISSION CONTROL HUB")
    println("======================================")

    // Gestores principales
    val droneManager = DroneManager()
    val queueManager = FlightQueueManager()
    val clientRegistry = TcpClientRegistry()

    val controlManager = FlightControlManager(queueManager) { clientId, token ->
        clientRegistry.sendMessage(
            clientId,
            TcpMessage(
                type = "PILOT_GRANTED",
                token = token
            )
        )
    }

    val historyManager = CommandHistoryManager()
    val telemetryManager = TelemetryManager()

    // Inicialización del dron
    val mode = droneManager.initialize()

    // Comunicación UDP con el dron
    val udpClient = TelloUdpClient(droneManager.droneIp)
    udpClient.open()

    udpClient.sendCommand("command")
    println("Respuesta SDK: ${udpClient.receiveResponse()}")

    if (mode.name == "REAL") {
        udpClient.sendCommand("port 8889 8890")
        println("Configuración de telemetría: ${udpClient.receiveResponse()}")
    }

    // Gestión de comandos de vuelo
    val flightCommandManager = FlightCommandManager(
        udpClient,
        controlManager
    )

    // Autenticación y servidor TCP
    val authenticationManager = AuthenticationManager()

    val password = System.getenv("TELLO_KEYSTORE_PASSWORD")
        ?: error("No se ha configurado TELLO_KEYSTORE_PASSWORD")

    val sslContext = SslContextProvider(
        File("C:/Users/03dal/Desktop/GitProjecteTello/ProjecteTello/certificates/tello-server.p12"),
        password.toCharArray()
    ).createContext()

    val tcpServer = TcpServer(sslContext)

    val clientHandler = TcpClientHandler(
        authenticationManager,
        clientRegistry,
        controlManager,
        flightCommandManager
    )

    // API REST
    val apiServer = ApiServer(
        queueManager,
        controlManager,
        historyManager,
        telemetryManager
    )

    // Recepción de telemetría
    val coroutineScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO
    )

    val watchdogManager = WatchdogManager()

    val telemetryReceiver = TelemetryReceiver(
        udpClient,
        TelloTelemetryParser(),
        telemetryManager,
        watchdogManager
    )

    telemetryReceiver.start(coroutineScope)

    // Watchdog de seguridad
    watchdogManager.start {
        try {
            println("Ejecutando aterrizaje de emergencia...")
            udpClient.sendCommand("land")
            udpClient.receiveResponse()
        } catch (e: Exception) {
            println("No se ha podido ejecutar el aterrizaje: ${e.message}")
        }
    }

    // PRUEBA DEL WATCHDOG (solo simulador)
    if (mode == DroneMode.SIMULATION) {

        Thread.sleep(2000)

        println("\n===== PRUEBA WATCHDOG =====")
        println("Desactivando telemetría del simulador...")

        udpClient.sendCommand("telemetryoff")
        println("Respuesta: ${udpClient.receiveResponse()}")

        println("Esperando la activación del watchdog...")

        // Damos tiempo suficiente para que detecte la pérdida.
        Thread.sleep(8000)

        println("Reactivando telemetría...")

        udpClient.sendCommand("telemetryon")
        println("Respuesta: ${udpClient.receiveResponse()}")
    }

    // Cierre ordenado del servidor
    val shutdownLatch = CountDownLatch(1)

    Runtime.getRuntime().addShutdownHook(Thread {

        println("\nCerrando servidor...")

        telemetryReceiver.stop()
        watchdogManager.stop()
        udpClient.close()
        coroutineScope.cancel()

        apiServer.stop()
        tcpServer.stop()

        queueManager.close()
        controlManager.stop()
        droneManager.stop()

        println("Servidor detenido.")

        shutdownLatch.countDown()
    })

    // Inicio de los servidores
    apiServer.start()

    thread(name = "TCP-Server", isDaemon = true) {
        tcpServer.start { clientSocket ->
            clientHandler.handle(clientSocket)
        }
    }

    println("--------------------------------------")
    println("Modo de funcionamiento: $mode")
    println("IP del dron: ${droneManager.droneIp}")
    println("Servidor en funcionamiento.")
    println("API disponible en http://localhost:8080")
    println("TCP seguro disponible en puerto 9090")
    println("--------------------------------------")

    shutdownLatch.await()
}