
package com.tellomission.client

import com.tellomission.model.TcpMessage
import java.io.File

fun main() {

    println("======================================")
    println("    PRUEBAS DE SEGURIDAD Y FIFO")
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

        pilot1 = TcpClientConnection(sslContext)
        pilot2 = TcpClientConnection(sslContext)

        // CONEXIONES
        println("\n--- CONEXIONES ---")

        check(pilot1.connect()) {
            "No se pudo conectar piloto1."
        }

        check(pilot2.connect()) {
            "No se pudo conectar piloto2."
        }

        println("Los dos pilotos están conectados.")

        // AUTENTICACIÓN PILOTO 1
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

        // AUTENTICACIÓN PILOTO 2
        println("\n--- AUTENTICACIÓN PILOTO 2 ---")

        var login2 = pilot2.sendMessage(
            TcpMessage(
                type = "LOGIN",
                username = "piloto2",
                password = "123456"
            )
        )

        if (login2?.type != "LOGIN_SUCCESS") {

            println("Registrando piloto2...")

            val register2 = pilot2.sendMessage(
                TcpMessage(
                    type = "REGISTER",
                    username = "piloto2",
                    password = "123456"
                )
            )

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

        // PILOTO 1 SOLICITA EL CONTROL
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

        // PILOTO 2 QUEDA EN COLA
        println("\n--- SOLICITUD DE CONTROL PILOTO 2 ---")

        val control2 = pilot2.sendMessage(
            TcpMessage(type = "REQUEST_CONTROL")
        )

        check(control2?.type == "WAITING_FOR_TURN") {
            "Piloto2 no ha quedado en espera."
        }

        println("Piloto2 está esperando en la cola.")

        // PRUEBA 1: PILOTO 2 INTENTA EJECUTAR COMANDOS
        println("\n--- PRUEBA 1: PILOTO SIN CONTROL ---")

        val unauthorizedCommand = pilot2.sendMessage(
            TcpMessage(
                type = "COMMAND",
                command = "takeoff",
                token = token1
            )
        )

        check(unauthorizedCommand?.type == "COMMAND_REJECTED") {
            "ERROR: un piloto sin control ha podido ejecutar comandos."
        }

        println("Correcto: piloto2 no puede ejecutar comandos.")

        // PRUEBA 2: PILOTO 2 INTENTA LIBERAR EL CONTROL
        println("\n--- PRUEBA 2: LIBERACIÓN NO AUTORIZADA ---")

        val unauthorizedRelease = pilot2.sendMessage(
            TcpMessage(
                type = "RELEASE_CONTROL",
                token = token1
            )
        )

        check(unauthorizedRelease?.type == "RELEASE_REJECTED") {
            "ERROR: piloto2 ha podido liberar el control de piloto1."
        }

        println("Correcto: piloto2 no puede liberar la sesión de piloto1.")

        // PRUEBA 3: TOKEN INCORRECTO
        println("\n--- PRUEBA 3: TOKEN INCORRECTO ---")

        val invalidTokenResponse = pilot1.sendMessage(
            TcpMessage(
                type = "COMMAND",
                command = "takeoff",
                token = "token-incorrecto"
            )
        )

        check(invalidTokenResponse?.type == "COMMAND_REJECTED") {
            "ERROR: se ha aceptado un token incorrecto."
        }

        println("Correcto: el servidor ha rechazado el token.")

        // PRUEBA 4: COMANDO NO PERMITIDO
        println("\n--- PRUEBA 4: COMANDO NO PERMITIDO ---")

        val invalidCommandResponse = pilot1.sendMessage(
            TcpMessage(
                type = "COMMAND",
                command = "dance",
                token = token1
            )
        )

        check(invalidCommandResponse?.type == "COMMAND_REJECTED") {
            "ERROR: se ha aceptado un comando no permitido."
        }

        println("Correcto: el comando dance ha sido rechazado.")

        // COMPROBAR QUE LOS COMANDOS VÁLIDOS SIGUEN FUNCIONANDO
        println("\n--- PRUEBA DE COMANDOS VÁLIDOS ---")

        val takeoffResponse = pilot1.sendMessage(
            TcpMessage(
                type = "COMMAND",
                command = "takeoff",
                token = token1
            )
        )

        check(takeoffResponse?.type == "COMMAND_ACCEPTED") {
            "Error ejecutando takeoff."
        }

        println("Takeoff aceptado.")

        Thread.sleep(2000)

        val landResponse = pilot1.sendMessage(
            TcpMessage(
                type = "COMMAND",
                command = "land",
                token = token1
            )
        )

        check(landResponse?.type == "COMMAND_ACCEPTED") {
            "Error ejecutando land."
        }

        println("Land aceptado.")

        // ESPERAR A QUE EXPIRE LA SESIÓN DE PILOTO 1
        println("\n--- PRUEBA FIFO Y TIMEOUT ---")

        println("Esperando la expiración automática de 60 segundos...")

        val granted2 = pilot2.waitForMessage(
            expectedType = "PILOT_GRANTED",
            timeoutSeconds = 70
        )

        check(granted2 != null) {
            "Piloto2 no ha recibido el control automáticamente."
        }

        val token2 = granted2.token
            ?: error("Piloto2 no ha recibido su token.")

        check(token1 != token2) {
            "Los tokens de ambos pilotos no deberían coincidir."
        }

        println("Correcto: piloto2 ha recibido el control.")

        // PILOTO 2 LIBERA EL CONTROL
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
        println(" TODAS LAS PRUEBAS COMPLETADAS")
        println("======================================")

    } catch (e: Exception) {

        println("\nERROR EN LA PRUEBA: ${e.message}")
        e.printStackTrace()

    } finally {
        pilot1?.close()
        pilot2?.close()
    }
}
