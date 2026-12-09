package com.tellomission.server

import com.tellomission.model.TelemetryData
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class TelemetryManager {

    private val _telemetry = MutableSharedFlow<TelemetryData>(
        replay = 1,
        extraBufferCapacity = 10
    )

    val telemetry = _telemetry.asSharedFlow()

    suspend fun publish(data: TelemetryData) {
        _telemetry.emit(data)
    }
}