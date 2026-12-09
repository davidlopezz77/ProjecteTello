package com.tellomission.model

import kotlinx.serialization.Serializable

@Serializable
data class TelemetryData(
    val battery: Int,
    val height: Int,
    val speedX: Int,
    val speedY: Int,
    val speedZ: Int,
    val temperature: Int,
    val isFlying: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)