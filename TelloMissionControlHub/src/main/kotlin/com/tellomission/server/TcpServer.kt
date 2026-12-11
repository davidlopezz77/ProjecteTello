package com.tellomission.server

import java.net.ServerSocket
import java.net.SocketException
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket

class TcpServer(
    private val sslContext: SSLContext,
    private val port: Int = 9090
) {

    private var serverSocket: SSLServerSocket? = null
    private var running = false

    fun start(onClientConnected: (SSLSocket) -> Unit) {
        if (running) {
            println("El servidor TCP ya está iniciado.")
            return
        }

        try {
            serverSocket = sslContext.serverSocketFactory
                .createServerSocket(port) as SSLServerSocket

            running = true

            println("Servidor TCP seguro iniciado en el puerto $port.")

            while (running) {
                try {
                    val clientSocket = serverSocket!!.accept() as SSLSocket

                    println("Nuevo cliente conectado: ${clientSocket.inetAddress.hostAddress}")

                    Thread {
                        try {
                            clientSocket.startHandshake()
                            onClientConnected(clientSocket)
                        } catch (e: Exception) {
                            println("Error en la conexión del cliente: ${e.message}")
                            clientSocket.close()
                        }
                    }.start()

                } catch (e: SocketException) {
                    if (running) {
                        println("Error en el socket TCP: ${e.message}")
                    }
                }
            }

        } catch (e: Exception) {
            println("Error al iniciar el servidor TCP: ${e.message}")
            stop()
        }
    }

    fun stop() {
        running = false
        serverSocket?.close()
        serverSocket = null

        println("Servidor TCP detenido.")
    }
}