package com.tellomission.api

import com.tellomission.server.TelemetryManager
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpHandler
import kotlinx.serialization.encodeToString

class TelemetryEndpoint(
    private val telemetryManager: TelemetryManager
) : HttpHandler {

    override fun handle(exchange: HttpExchange) {
        if (exchange.requestMethod != "GET") {
            ApiResponse.sendJson(
                exchange,
                405,
                """{"error":"Method not allowed"}"""
            )
            return
        }

        try {
            val telemetry = telemetryManager.telemetry.replayCache.firstOrNull()

            if (telemetry == null) {
                ApiResponse.sendJson(
                    exchange,
                    404,
                    """{"error":"No telemetry available"}"""
                )
                return
            }

            val response = JsonConfig.json.encodeToString(telemetry)

            ApiResponse.sendJson(exchange, 200, response)

        } catch (e: Exception) {
            ApiResponse.sendJson(
                exchange,
                500,
                """{"error":"Internal server error"}"""
            )
        }
    }
}