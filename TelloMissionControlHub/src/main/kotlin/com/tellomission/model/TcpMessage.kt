package com.tellomission.model

import kotlinx.serialization.Serializable

@Serializable
data class TcpMessage(
    val type: String,
    val username: String? = null,
    val password: String? = null,
    val command: String? = null,
    val token: String? = null
)