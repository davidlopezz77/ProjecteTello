package com.tellomission.model

import kotlinx.serialization.Serializable

@Serializable
data class UserAccount(
    val username: String,
    val salt: String,
    val passwordHash: String
)