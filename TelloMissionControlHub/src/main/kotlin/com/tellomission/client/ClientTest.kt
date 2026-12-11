
package com.tellomission.client

import com.tellomission.model.TcpMessage
import java.io.File

fun main() {
    println("================================")
    println("       TELLO CLIENT TEST")
    println("================================")

    try {
        val password = System.getenv("TELLO_KEYSTORE_PASSWORD")
            ?: error("No se ha configurado TELLO_KEYSTORE_PASSWORD")

        val sslContext = ClientSslContextProvider(
            trustStoreFile = File("certificates/tello-truststore.p12"),
            trustStorePassword = password.toCharArray()
        ).createContext()

        val connection = TcpClientConnection(
            sslContext = sslContext,
            host = "localhost",
            port = 9090
        )

        if (connection.connect()) {
            println("Conexión TLS establecida.")

            val response = connection.sendMessage(
                TcpMessage(
                    type = "LOGIN",
                    username = "piloto1",
                    password = "123456"
                )
            )

            println("Respuesta del servidor: ${response?.type}")

            val controlResponse = connection.sendMessage(
                TcpMessage(
                    type = "REQUEST_CONTROL"
                )
            )

            println("Respuesta de control: ${controlResponse?.type}")
            println("Token recibido: ${controlResponse?.token}")


            connection.close()
        } else {
            println("No se ha podido establecer la conexión.")
        }

    } catch (e: Exception) {
        println("Error durante la prueba: ${e.message}")
        e.printStackTrace()
    }
}
