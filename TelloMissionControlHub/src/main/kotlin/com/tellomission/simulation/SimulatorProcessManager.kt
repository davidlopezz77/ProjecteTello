
package com.tellomission.simulation

import com.tellomission.config.TelloConfig
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class SimulatorProcessManager {

    private var process: Process? = null

    @Synchronized
    fun startSimulator(): Boolean {

        if (process?.isAlive == true) {
            println("El simulador ya está en ejecución.")
            return true
        }

        return try {

            val javaExecutable = if (
                System.getProperty("os.name").lowercase().contains("win")
            ) "java.exe" else "java"

            val javaPath = File(
                System.getProperty("java.home"),
                "bin/$javaExecutable"
            ).absolutePath

            val classpath = System.getProperty("java.class.path")

            val command = listOf(
                javaPath,
                "-cp",
                classpath,
                "com.tellomission.simulation.TelloSimulator"
            )

            val processBuilder = ProcessBuilder(command)
            processBuilder.redirectErrorStream(true)

            val simulatorProcess = processBuilder.start()
            process = simulatorProcess

            val startupSignal = CountDownLatch(1)

            println("Proceso del simulador iniciado. Esperando disponibilidad...")

            thread(name = "Simulator-Output", isDaemon = true) {

                simulatorProcess.inputStream
                    .bufferedReader()
                    .use { reader ->

                        var line = reader.readLine()

                        while (line != null) {

                            println("[SIMULADOR] $line")

                            if (line.contains("Simulador UDP iniciado.")) {
                                startupSignal.countDown()
                            }

                            line = reader.readLine()
                        }
                    }
            }

            val ready = startupSignal.await(
                TelloConfig.SIMULATOR_START_TIMEOUT_SECONDS,
                TimeUnit.SECONDS
            )

            if (ready && simulatorProcess.isAlive) {

                println("Simulador iniciado y preparado correctamente.")
                true

            } else {

                println("Error: el simulador no ha podido inicializarse.")

                stopProcess(simulatorProcess)
                process = null

                false
            }

        } catch (e: Exception) {

            println("Error al iniciar el simulador: ${e.message}")

            process?.let { stopProcess(it) }
            process = null

            false
        }
    }

    @Synchronized
    fun stopSimulator() {

        val currentProcess = process

        if (currentProcess != null) {

            stopProcess(currentProcess)
            process = null

        } else {

            println("El simulador no está en ejecución.")
        }
    }

    private fun stopProcess(currentProcess: Process) {

        if (currentProcess.isAlive) {

            println("Deteniendo simulador...")

            currentProcess.destroy()

            if (
                !currentProcess.waitFor(
                    TelloConfig.SIMULATOR_STOP_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS
                )
            ) {

                println("El simulador no responde. Forzando cierre...")

                currentProcess.destroyForcibly()
                currentProcess.waitFor()
            }

            println("Simulador detenido correctamente.")

        } else {

            println("El proceso del simulador ya había finalizado.")
        }
    }
}
