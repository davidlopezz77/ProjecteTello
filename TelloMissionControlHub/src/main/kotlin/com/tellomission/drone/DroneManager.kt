
package com.tellomission.drone

import com.tellomission.config.TelloConfig
import com.tellomission.model.DroneMode
import com.tellomission.simulation.SimulatorProcessManager

class DroneManager {

    private val simulator = SimulatorProcessManager()
    private val realConnection = TelloConnection()

    var mode: DroneMode = DroneMode.SIMULATION
        private set

    var droneIp: String = TelloConfig.SIMULATOR_IP
        private set

    private var initialized = false

    @Synchronized
    fun initialize(): DroneMode {

        if (initialized) {
            println("Drone Manager ya está inicializado.")
            return mode
        }

        println("Detectando DJI Tello...")

        mode = if (realConnection.detectDrone()) {

            println("DJI Tello detectado.")
            println("Modo Real activado.")

            droneIp = TelloConfig.REAL_DRONE_IP

            DroneMode.REAL

        } else {

            println("DJI Tello no detectado.")
            println("Activando modo Simulacion...")

            val started = simulator.startSimulator()

            if (!started) {
                error("No se ha podido iniciar el simulador.")
            }

            droneIp = TelloConfig.SIMULATOR_IP

            DroneMode.SIMULATION
        }

        initialized = true

        println("IP del dron: $droneIp")

        return mode
    }

    @Synchronized
    fun stop() {

        println("Cerrando Drone Manager...")

        if (mode == DroneMode.SIMULATION) {
            simulator.stopSimulator()
        }

        initialized = false

        println("Drone Manager detenido.")
    }
}
