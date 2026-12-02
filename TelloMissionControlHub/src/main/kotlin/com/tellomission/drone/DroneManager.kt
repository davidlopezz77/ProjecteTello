
package com.tellomission.drone

import com.tellomission.model.DroneMode
import com.tellomission.simulation.SimulatorProcessManager

class DroneManager {

    private val simulator = SimulatorProcessManager()

    private val realConnection = TelloConnection()

    private var activeConnection: TelloConnection? = null

    var mode: DroneMode = DroneMode.SIMULATION
        private set

    fun initialize(): DroneMode {

        println("Detectando DJI Tello...")

        mode = if (realConnection.detectDrone()) {

            println("DJI Tello detectado.")
            println("Modo Real activado.")

            activeConnection = realConnection

            DroneMode.REAL

        } else {

            println("DJI Tello no detectado.")
            println("Activando modo Simulacion...")

            simulator.startSimulator()

            activeConnection = TelloConnection("127.0.0.1")

            DroneMode.SIMULATION
        }

        return mode
    }

    fun stop() {

        println("Cerrando Drone Manager...")

        simulator.stopSimulator()

        println("Drone Manager detenido.")
    }
}
