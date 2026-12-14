
package com.tellomission.client

import com.tellomission.api.JsonConfig
import com.tellomission.model.TcpMessage
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.net.InetSocketAddress
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket

class TcpClientConnection(
    private val sslContext: SSLContext,
    private val host: String = "localhost",
    private val port: Int = 9090
) {

    private var socket: SSLSocket? = null
    private var writer: java.io.BufferedWriter? = null

    private val incomingMessages = LinkedBlockingQueue<TcpMessage>()

    private val writerLock = Any()

    @Volatile
    private var connected = false

    fun connect(): Boolean {
        return try {
            val newSocket =
                sslContext.socketFactory.createSocket() as SSLSocket

// Verificar la identidad del servidor durante el handshake TLS.
            val sslParameters = newSocket.sslParameters
            sslParameters.endpointIdentificationAlgorithm = "HTTPS"
            newSocket.sslParameters = sslParameters

            newSocket.connect(InetSocketAddress(host, port), 5000)
            newSocket.startHandshake()

            socket = newSocket
            writer = newSocket.outputStream.bufferedWriter()
            connected = true

            // Hilo independiente para recibir mensajes del servidor.
            val receiverThread = Thread {
                try {
                    val reader = newSocket.inputStream.bufferedReader()

                    while (connected) {
                        val line = reader.readLine() ?: break

                        val message =
                            JsonConfig.json.decodeFromString<TcpMessage>(line)

                        incomingMessages.put(message)
                    }
                } catch (e: Exception) {
                    if (connected) {
                        println("Error recibiendo mensajes: ${e.message}")
                    }
                } finally {
                    connected = false
                }
            }

            receiverThread.name = "Tello-TCP-Receiver"
            receiverThread.isDaemon = true
            receiverThread.start()

            println("Conectado al servidor TCP seguro.")
            true

        } catch (e: Exception) {
            println("Error de conexión: ${e.message}")
            close()
            false
        }
    }

    fun sendMessage(message: TcpMessage): TcpMessage? {
        val currentWriter = writer ?: return null

        return try {
            synchronized(writerLock) {
                currentWriter.write(
                    JsonConfig.json.encodeToString(message)
                )
                currentWriter.newLine()
                currentWriter.flush()
            }

            // Esperar la respuesta del servidor.
            incomingMessages.poll(10, TimeUnit.SECONDS)

        } catch (e: Exception) {
            println("Error enviando mensaje: ${e.message}")
            null
        }
    }

    // Esperar un mensaje concreto enviado de forma asíncrona.
    fun waitForMessage(
        expectedType: String,
        timeoutSeconds: Long = 70
    ): TcpMessage? {

        val deadline = System.currentTimeMillis() +
                timeoutSeconds * 1000

        while (connected) {
            val remaining = deadline - System.currentTimeMillis()

            if (remaining <= 0) {
                return null
            }

            val message = incomingMessages.poll(
                remaining,
                TimeUnit.MILLISECONDS
            ) ?: return null

            if (message.type == expectedType) {
                return message
            }

            println("Mensaje recibido mientras esperábamos $expectedType: ${message.type}")
        }

        return null
    }

    fun close() {
        connected = false

        try {
            socket?.close()
        } catch (e: Exception) {
            println("Error cerrando conexión: ${e.message}")
        } finally {
            socket = null
            writer = null
            incomingMessages.clear()
        }

        println("Conexión TCP cerrada.")
    }
}
