package com.tellomission.model

import kotlinx.serialization.Serializable

@Serializable
data class CommandHistoryEntry(
    val clientId: String,
    val command: String,
    val timestamp: Long = System.currentTimeMillis(),
    val successful: Boolean
)