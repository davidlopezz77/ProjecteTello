
package com.tellomission.client

import com.tellomission.model.TcpMessage
import java.io.File

fun main() {

    println("======================================")
    println("       TELLO FIFO CONCURRENCY TEST")
    println("======================================")

    var pilot1: TcpClientConnection? = null
    var pilot2: TcpClientConnection? = null

    try {
        val password = System.getenv("TELLO_KEYSTORE_PASSWORD")
            ?: error("No se ha configurado TELLO_KEYSTORE_PASSWORD")

        val sslContext = ClientSslContextProvider(
            trustStoreFile = File("certificates/tello-truststore.p12"),
            trustStorePassword = password.toCharArray()
        ).createContext()

        // Crear las dos conexiones.
        pilot1 = TcpClientConnection(sslContext)
        pilot2 = TcpClientConnection(sslContext)

        println("\n--- CONEXIONES ---")

        check(pilot1.connect()) {
            "No se pudo conectar piloto1."
        }

        check(pilot2.connect()) {
            "No se pudo conectar piloto2."
        }

        println("Los dos pilotos están conectados.")

        // PILOTO 1: iniciar sesión.
        println("\n--- AUTENTICACIÓN PILOTO 1 ---")

        val login1 = pilot1.sendMessage(
            TcpMessage(
                type = "LOGIN",
                username = "piloto1",
                password = "123456"
            )
        )

        check(login1?.type == "LOGIN_SUCCESS") {
            "Error autenticando piloto1."
        }

        println("Piloto1 autenticado.")

        // PILOTO 2: intentar iniciar sesión.
        println("\n--- AUTENTICACIÓN PILOTO 2 ---")

        var login2 = pilot2.sendMessage(
            TcpMessage(
                type = "LOGIN",
                username = "piloto2",
                password = "123456"
            )
        )

        if (login2?.type != "LOGIN_SUCCESS") {

            println("Piloto2 no existe. Intentando registrarlo...")

            val register2 = pilot2.sendMessage(
                TcpMessage(
                    type = "REGISTER",
                    username = "piloto2",
                    password = "123456"
                )
            )

            println("Registro: ${register2?.type}")

            check(register2?.type == "REGISTER_SUCCESS") {
                "No se pudo registrar piloto2."
            }

            login2 = pilot2.sendMessage(
                TcpMessage(
                    type = "LOGIN",
                    username = "piloto2",
                    password = "123456"
                )
            )
        }

        check(login2?.type == "LOGIN_SUCCESS") {
            "Error autenticando piloto2."
        }

        println("Piloto2 autenticado.")

        // PILOTO 1: solicitar el control.
        println("\n--- SOLICITUD DE CONTROL PILOTO 1 ---")

        val control1 = pilot1.sendMessage(
            TcpMessage(type = "REQUEST_CONTROL")
        )

        check(control1?.type == "PILOT_GRANTED") {
            "Piloto1 no ha recibido el control."
        }

        val token1 = control1.token
            ?: error("Piloto1 no ha recibido su token.")

        println("Piloto1 tiene el control.")
        println("Token: $token1")

        // PILOTO 2: solicitar el control.
        println("\n--- SOLICITUD DE CONTROL PILOTO 2 ---")

        val control2 = pilot2.sendMessage(
            TcpMessage(type = "REQUEST_CONTROL")
        )

        check(control2?.type == "WAITING_FOR_TURN") {
            "Piloto2 no ha quedado en espera."
        }

        println("Piloto2 está esperando en la cola.")

        // PILOTO 1: mantener el control hasta que expire la sesión.
        println("\n--- ESPERANDO TIMEOUT DE PILOTO 1 ---")

        println("Piloto1 mantiene el control.")
        println("La sesión expirará automáticamente en 60 segundos.")
        println("Esperando la concesión automática a piloto2...")

        // PILOTO 2: esperar la concesión automática.
        println("\n--- CONCESIÓN AUTOMÁTICA PILOTO 2 ---")

        val granted2 = pilot2.waitForMessage(
            expectedType = "PILOT_GRANTED",
            timeoutSeconds = 70
        )

        check(granted2 != null) {
            "Piloto2 no ha recibido la concesión del control."
        }

        val token2 = granted2.token
            ?: error("Piloto2 no ha recibido su token.")

        println("¡Piloto2 ha recibido el control!")
        println("Token: $token2")

        check(token1 != token2) {
            "Los tokens de ambos pilotos no deberían coincidir."
        }

        // PILOTO 2: liberar el control.
        println("\n--- LIBERACIÓN PILOTO 2 ---")

        val release2 = pilot2.sendMessage(
            TcpMessage(
                type = "RELEASE_CONTROL",
                token = token2
            )
        )

        check(release2?.type == "CONTROL_RELEASED") {
            "Piloto2 no ha podido liberar el control."
        }

        println("Piloto2 ha liberado el control.")

        println("\n======================================")
        println("       PRUEBA FIFO COMPLETADA")
        println("======================================")

    } catch (e: Exception) {

        println("\nERROR EN LA PRUEBA: ${e.message}")
        e.printStackTrace()

    } finally {
        pilot1?.close()
        pilot2?.close()
    }
}
