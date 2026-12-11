
package com.tellomission.drone

import com.tellomission.model.DroneMode
import com.tellomission.simulation.SimulatorProcessManager

class DroneManager {

    private val simulator = SimulatorProcessManager()
    private val realConnection = TelloConnection()

    var mode: DroneMode = DroneMode.SIMULATION
        private set

    var droneIp: String = "127.0.0.1"
        private set

    fun initialize(): DroneMode {

        println("Detectando DJI Tello...")

        mode = if (realConnection.detectDrone()) {

            println("DJI Tello detectado.")
            println("Modo Real activado.")

            droneIp = "192.168.10.1"

            DroneMode.REAL

        } else {

            println("DJI Tello no detectado.")
            println("Activando modo Simulacion...")

            val started = simulator.startSimulator()

            if (!started) {
                error("No se ha podido iniciar el simulador.")
            }

            droneIp = "127.0.0.1"

            DroneMode.SIMULATION
        }

        println("IP del dron: $droneIp")

        return mode
    }

    fun stop() {

        println("Cerrando Drone Manager...")

        simulator.stopSimulator()

        println("Drone Manager detenido.")
    }
}
