package com.tellomission.client

import com.tellomission.api.JsonConfig
import com.tellomission.model.TcpMessage
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.net.InetSocketAddress
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket

class TcpClientConnection(
    private val sslContext: SSLContext,
    private val host: String = "localhost",
    private val port: Int = 9090
) {

    private var socket: SSLSocket? = null
    private var reader: java.io.BufferedReader? = null
    private var writer: java.io.BufferedWriter? = null

    fun connect(): Boolean {
        return try {
            val newSocket = sslContext.socketFactory.createSocket() as SSLSocket

            newSocket.connect(InetSocketAddress(host, port), 5000)
            newSocket.startHandshake()

            socket = newSocket
            reader = newSocket.inputStream.bufferedReader()
            writer = newSocket.outputStream.bufferedWriter()

            println("Conectado al servidor TCP seguro.")
            true

        } catch (e: Exception) {
            println("Error de conexión: ${e.message}")
            close()
            false
        }
    }

    fun sendMessage(message: TcpMessage): TcpMessage? {
        val currentReader = reader ?: return null
        val currentWriter = writer ?: return null

        return try {
            currentWriter.write(JsonConfig.json.encodeToString(message))
            currentWriter.newLine()
            currentWriter.flush()

            val response = currentReader.readLine() ?: return null

            JsonConfig.json.decodeFromString<TcpMessage>(response)

        } catch (e: Exception) {
            println("Error enviando mensaje: ${e.message}")
            null
        }
    }

    fun close() {
        try {
            socket?.close()
        } catch (e: Exception) {
            println("Error cerrando conexión: ${e.message}")
        } finally {
            socket = null
            reader = null
            writer = null
        }

        println("Conexión TCP cerrada.")
    }
}