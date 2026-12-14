
package com.tellomission.server

import java.net.SocketException
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket

class TcpServer(
    private val sslContext: SSLContext,
    private val port: Int = 9090
) {

    @Volatile
    private var serverSocket: SSLServerSocket? = null

    @Volatile
    private var running = false

    fun start(onClientConnected: (SSLSocket) -> Unit) {

        if (running) {
            println("El servidor TCP ya está iniciado.")
            return
        }

        var listeningSocket: SSLServerSocket? = null

        try {
            val newServerSocket = sslContext.serverSocketFactory
                .createServerSocket(port) as SSLServerSocket

            listeningSocket = newServerSocket
            serverSocket = newServerSocket
            running = true

            println("Servidor TCP seguro iniciado en el puerto $port.")

            while (running) {
                try {
                    val clientSocket = newServerSocket.accept() as SSLSocket

                    println(
                        "Nuevo cliente conectado: ${clientSocket.inetAddress.hostAddress}"
                    )

                    val clientThread = Thread({

                        try {
                            clientSocket.use { socket ->
                                // Establecer la conexión TLS.
                                socket.startHandshake()

                                // Entregar el socket al gestor del cliente.
                                onClientConnected(socket)
                            }

                        } catch (e: Exception) {
                            println(
                                "Error en la conexión del cliente: ${e.message}"
                            )
                        }

                    }, "Tello-TCP-Client-${clientSocket.inetAddress.hostAddress}")

                    clientThread.isDaemon = true
                    clientThread.start()

                } catch (e: SocketException) {

                    if (running) {
                        println("Error en el socket TCP: ${e.message}")
                    }

                    break
                }
            }

        } catch (e: Exception) {
            println("Error al iniciar el servidor TCP: ${e.message}")

        } finally {
            running = false

            try {
                listeningSocket?.close()
            } catch (e: Exception) {
                println("Error cerrando el socket del servidor: ${e.message}")
            }

            serverSocket = null
        }
    }

    fun stop() {
        running = false

        try {
            serverSocket?.close()
        } catch (e: Exception) {
            println("Error deteniendo el servidor TCP: ${e.message}")
        } finally {
            serverSocket = null
        }

        println("Servidor TCP detenido.")
    }
}
