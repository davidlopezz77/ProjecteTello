
package com.tellomission.server

import com.tellomission.model.TelemetryData
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class TelemetryManager {

    private val _telemetry = MutableSharedFlow<TelemetryData>(
        replay = 1,
        extraBufferCapacity = 10,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    val telemetry = _telemetry.asSharedFlow()

    /**
     * Publica la telemetría para todos los consumidores.
     * Si el búfer se llena, descarta los datos más antiguos.
     */
    fun publish(data: TelemetryData) {

        val published = _telemetry.tryEmit(data)

        if (!published) {
            println("No se ha podido publicar la telemetría.")
        }
    }
}
