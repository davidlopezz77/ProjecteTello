
package com.tellomission.server

import com.tellomission.config.TelloConfig
import java.net.SocketException
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import java.util.concurrent.atomic.AtomicBoolean

class TcpServer(
    private val sslContext: SSLContext,
    private val port: Int = TelloConfig.TCP_SERVER_PORT
) {

    private val running = AtomicBoolean(false)

    @Volatile
    private var serverSocket: SSLServerSocket? = null

    init {
        require(port in 1..65535) {
            "El puerto debe estar entre 1 y 65535."
        }
    }

    /**
     * Inicia el servidor TCP seguro.
     */
    fun start(onClientConnected: (SSLSocket) -> Unit) {

        if (!running.compareAndSet(false, true)) {
            println("El servidor TCP ya está iniciado.")
            return
        }

        var listeningSocket: SSLServerSocket? = null

        try {

            val newServerSocket = sslContext.serverSocketFactory
                .createServerSocket(port) as SSLServerSocket

            listeningSocket = newServerSocket
            serverSocket = newServerSocket

            println("Servidor TCP seguro iniciado en el puerto $port.")

            while (running.get()) {

                try {

                    val clientSocket =
                        newServerSocket.accept() as SSLSocket

                    println(
                        "Nuevo cliente conectado: ${clientSocket.inetAddress.hostAddress}"
                    )

                    // Cada cliente se gestiona en su propio hilo.
                    val clientThread = Thread({

                        try {

                            // Establecemos la conexión TLS.
                            clientSocket.startHandshake()

                            println(
                                "Conexión TLS establecida con ${clientSocket.inetAddress.hostAddress}."
                            )

                            // Entregamos el socket al gestor del cliente.
                            // TcpClientHandler se encarga de cerrarlo.
                            onClientConnected(clientSocket)

                        } catch (e: Exception) {

                            println(
                                "Error en la conexión del cliente: ${e.message}"
                            )

                        } finally {

                            try {
                                clientSocket.close()
                            } catch (e: Exception) {
                                println(
                                    "Error cerrando el socket del cliente: ${e.message}"
                                )
                            }
                        }

                    }, "Tello-TCP-Client-${clientSocket.inetAddress.hostAddress}")

                    clientThread.isDaemon = true
                    clientThread.start()

                } catch (e: SocketException) {

                    if (running.get()) {
                        println(
                            "Error en el socket TCP: ${e.message}"
                        )
                    }

                    break
                }
            }

        } catch (e: Exception) {

            if (running.get()) {
                println(
                    "Error al iniciar el servidor TCP: ${e.message}"
                )
            }

        } finally {

            running.set(false)

            try {
                listeningSocket?.close()
            } catch (e: Exception) {
                println(
                    "Error cerrando el socket del servidor: ${e.message}"
                )
            }

            if (serverSocket === listeningSocket) {
                serverSocket = null
            }

            println("Bucle del servidor TCP finalizado.")
        }
    }

    /**
     * Detiene el servidor TCP.
     */
    fun stop() {

        if (!running.getAndSet(false)) {
            println("El servidor TCP ya estaba detenido.")
            return
        }

        try {

            // Cerrar el socket desbloquea accept().
            serverSocket?.close()

        } catch (e: Exception) {

            println(
                "Error deteniendo el servidor TCP: ${e.message}"
            )

        } finally {

            serverSocket = null
        }

        println("Servidor TCP detenido.")
    }
}
