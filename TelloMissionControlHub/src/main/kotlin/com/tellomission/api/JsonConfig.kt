package com.tellomission.api

import kotlinx.serialization.json.Json

object JsonConfig {

    val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }
}