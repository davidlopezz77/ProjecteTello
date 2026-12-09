package com.tellomission.drone

import com.tellomission.model.TelemetryData

class TelloTelemetryParser {

    fun parse(data: String): TelemetryData? {
        return try {
            val values = data.split(";")
                .mapNotNull { field ->
                    val parts = field.split(":", limit = 2)

                    if (parts.size == 2) {
                        parts[0].trim() to parts[1].trim()
                    } else {
                        null
                    }
                }
                .toMap()

            val battery = values["bat"]?.toIntOrNull() ?: return null
            val height = values["h"]?.toIntOrNull() ?: return null

            val speedX = values["vgx"]?.toIntOrNull() ?: return null
            val speedY = values["vgy"]?.toIntOrNull() ?: return null
            val speedZ = values["vgz"]?.toIntOrNull() ?: return null

            val tempLow = values["templ"]?.toIntOrNull() ?: return null
            val tempHigh = values["temph"]?.toIntOrNull() ?: return null

            TelemetryData(
                battery = battery,
                height = height,
                speedX = speedX,
                speedY = speedY,
                speedZ = speedZ,
                temperature = (tempLow + tempHigh) / 2,
                isFlying = height > 0
            )

        } catch (e: Exception) {
            println("Error interpretando la telemetría: ${e.message}")
            null
        }
    }
}