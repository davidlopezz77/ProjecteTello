
package com.tellomission.drone

import com.tellomission.model.TelemetryData

class TelloTelemetryParser {

    fun parse(data: String): TelemetryData? {

        if (data.isBlank()) {
            return null
        }

        return try {

            // Dividimos el mensaje en campos separados por ;
            val fields = data.trim().split(";")

            val values = mutableMapOf<String, String>()

            for (field in fields) {

                val parts = field.split(":", limit = 2)

                if (parts.size != 2) {
                    continue
                }

                val key = parts[0].trim()
                val value = parts[1].trim()

                if (key.isEmpty() || value.isEmpty()) {
                    continue
                }

                // Evitamos aceptar campos duplicados.
                if (values.containsKey(key)) {
                    println("Telemetría descartada: campo duplicado ($key).")
                    return null
                }

                values[key] = value
            }

            // Extraemos los campos necesarios.
            val battery = values["bat"]?.toIntOrNull()
                ?: return null

            val height = values["h"]?.toIntOrNull()
                ?: return null

            val speedX = values["vgx"]?.toIntOrNull()
                ?: return null

            val speedY = values["vgy"]?.toIntOrNull()
                ?: return null

            val speedZ = values["vgz"]?.toIntOrNull()
                ?: return null

            val tempLow = values["templ"]?.toIntOrNull()
                ?: return null

            val tempHigh = values["temph"]?.toIntOrNull()
                ?: return null

            // Validamos los valores recibidos.
            if (battery !in 0..100) {
                println("Telemetría descartada: batería fuera de rango.")
                return null
            }

            if (height < 0) {
                println("Telemetría descartada: altura negativa.")
                return null
            }

            if (tempLow > tempHigh) {
                println("Telemetría descartada: temperaturas inconsistentes.")
                return null
            }

            // Construimos el objeto de telemetría.
            TelemetryData(
                battery = battery,
                height = height,
                speedX = speedX,
                speedY = speedY,
                speedZ = speedZ,
                temperature = ((tempLow.toLong() + tempHigh.toLong()) / 2).toInt(),
                isFlying = height > 0
            )

        } catch (e: Exception) {

            println(
                "Error interpretando la telemetría: ${e.message}"
            )

            null
        }
    }
}
