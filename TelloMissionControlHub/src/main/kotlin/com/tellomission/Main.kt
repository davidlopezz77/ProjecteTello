
package com.tellomission

import com.tellomission.drone.DroneManager
import java.util.concurrent.CountDownLatch

fun main() {

    println("======================================")
    println("       TELLO MISSION CONTROL HUB")
    println("======================================")

    val droneManager = DroneManager()

    val shutdownLatch = CountDownLatch(1)

    Runtime.getRuntime().addShutdownHook(
        Thread {
            println("\nCerrando servidor...")

            droneManager.stop()

            println("Servidor detenido.")
            shutdownLatch.countDown()
        }
    )

    val mode = droneManager.initialize()

    println("--------------------------------------")
    println("Modo de funcionamiento: $mode")
    println("Servidor en funcionamiento.")
    println("--------------------------------------")

    shutdownLatch.await()
}
