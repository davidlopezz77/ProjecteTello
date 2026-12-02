
package com.tellomission.simulation

class SimulatorProcessManager {

    private var process: Process? = null

    fun startSimulator() {

        if (process != null && process!!.isAlive) {
            println("El simulador ya está en ejecución.")
            return
        }

        try {

            val javaPath = System.getProperty("java.home") +
                    "/bin/java"

            val classpath = System.getProperty("java.class.path")

            val command = listOf(
                javaPath,
                "-cp",
                classpath,
                "com.tellomission.simulation.TelloSimulator"
            )

            val processBuilder = ProcessBuilder(command)

            processBuilder.redirectErrorStream(true)

            process = processBuilder.start()

            println("Simulador iniciado correctamente.")

            // Lectura de la salida del proceso hijo
            Thread {

                process?.inputStream?.bufferedReader()?.use { reader ->

                    var line = reader.readLine()

                    while (line != null) {
                        println("[SIMULADOR] $line")
                        line = reader.readLine()
                    }
                }

            }.apply {
                isDaemon = true
                start()
            }

        } catch (e: Exception) {
            println("Error al iniciar el simulador: ${e.message}")
        }
    }

    fun stopSimulator() {

        val currentProcess = process

        if (currentProcess != null && currentProcess.isAlive) {

            println("Deteniendo simulador...")

            currentProcess.destroy()

            if (!currentProcess.waitFor(3, java.util.concurrent.TimeUnit.SECONDS)) {
                currentProcess.destroyForcibly()
            }

            println("Simulador detenido correctamente.")

        } else {
            println("El simulador no está en ejecución.")
        }

        process = null
    }
}
