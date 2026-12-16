
package com.tellomission

import com.tellomission.api.ApiServer
import com.tellomission.config.TelloConfig
import com.tellomission.drone.DroneManager
import com.tellomission.drone.FlightCommandManager
import com.tellomission.drone.TelemetryReceiver
import com.tellomission.drone.TelloTelemetryParser
import com.tellomission.drone.TelloUdpClient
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

    // Comprobar la configuración de seguridad antes de iniciar el dron.
    val password = System.getenv("TELLO_KEYSTORE_PASSWORD")
        ?: error("No se ha configurado TELLO_KEYSTORE_PASSWORD")

    // Cargar certificado TLS del servidor.
    val keystoreFile = File(TelloConfig.KEYSTORE_PATH)

    check(keystoreFile.isFile) {
        "No se encuentra el certificado del servidor: ${keystoreFile.absolutePath}"
    }

    val sslContext = SslContextProvider(
        keystoreFile,
        password.toCharArray()
    ).createContext()

    // Gestores principales.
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

    // Inicialización del dron.
    val mode = droneManager.initialize()

    // Comunicación UDP con el dron.
    val udpClient = TelloUdpClient(droneManager.droneIp)
    udpClient.open()

    // El SDK ya se ha activado durante la detección del dron.
// Comprobamos la comunicación enviando un comando de consulta.
    try {
        val response = udpClient.sendCommandAndReceiveResponse("battery?")

        println("Nivel de batería del Tello: $response")

        check(response.toIntOrNull() != null) {
            "El Tello no ha devuelto un nivel de batería válido."
        }

    } catch (e: Exception) {
        udpClient.close()
        droneManager.stop()

        throw IllegalStateException(
            "No se ha podido establecer la comunicación con el dron.",
            e
        )
    }

    // Gestión de comandos de vuelo.
    val flightCommandManager = FlightCommandManager(
        udpClient,
        controlManager,
        historyManager
    )

    // Autenticación y servidor TCP.
    val authenticationManager = AuthenticationManager()

    val tcpServer = TcpServer(sslContext)

    val clientHandler = TcpClientHandler(
        authenticationManager,
        clientRegistry,
        controlManager,
        flightCommandManager
    )

    // API REST.
    val apiServer = ApiServer(
        queueManager,
        controlManager,
        historyManager,
        telemetryManager
    )

    // Recepción de telemetría.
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

    // Watchdog de seguridad.
    watchdogManager.start {

        try {
            println("Ejecutando aterrizaje de emergencia...")

            val response =
                udpClient.sendCommandAndReceiveResponse(
                    TelloConfig.LAND_COMMAND
                )

            if (response.equals("ok", ignoreCase = true)) {
                println("Aterrizaje de emergencia confirmado por el dron.")
            } else {
                println("El dron no ha confirmado el aterrizaje: $response")
            }

        } catch (e: Exception) {
            println(
                "No se ha podido ejecutar el aterrizaje: ${e.message}"
            )
        }
    }

    // Cierre ordenado del servidor.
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

    // Inicio de los servidores.
    apiServer.start()

    thread(name = "TCP-Server", isDaemon = true) {
        tcpServer.start { clientSocket ->
            clientHandler.handle(clientSocket)
        }
    }

    println("--------------------------------------")
    println("Modo de funcionamiento: $mode")
    println("IP del dron: ${droneManager.droneIp}")
    println(
        "API disponible en http://${TelloConfig.HTTP_HOST}:${TelloConfig.HTTP_SERVER_PORT}"
    )
    println(
        "TCP seguro disponible en puerto ${TelloConfig.TCP_SERVER_PORT}"
    )
    println("Servidor en funcionamiento.")
    println("--------------------------------------")

    shutdownLatch.await()
}
