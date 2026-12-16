package com.tellomission.api

import com.tellomission.server.TelemetryManager
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpHandler
import kotlinx.serialization.encodeToString

class TelemetryEndpoint(
    private val telemetryManager: TelemetryManager
) : HttpHandler {

    override fun handle(exchange: HttpExchange) {

        // Solo permitimos solicitudes GET.
        if (exchange.requestMethod != "GET") {

            exchange.responseHeaders.set("Allow", "GET")

            ApiResponse.sendJson(
                exchange,
                405,
                """{"error":"Method not allowed"}"""
            )

            return
        }

        try {

            // Obtenemos la última telemetría disponible.
            val telemetry = telemetryManager.telemetry.replayCache.firstOrNull()

            // Comprobamos si todavía no hay datos.
            if (telemetry == null) {

                ApiResponse.sendJson(
                    exchange,
                    404,
                    """{"error":"No telemetry available"}"""
                )

                return
            }

            // Convertimos el objeto a JSON.
            val response = JsonConfig.json.encodeToString(telemetry)

            // Enviamos la respuesta.
            ApiResponse.sendJson(
                exchange,
                200,
                response
            )

        } catch (e: Exception) {

            println("Error en TelemetryEndpoint: ${e.message}")

            ApiResponse.sendJson(
                exchange,
                500,
                """{"error":"Internal server error"}"""
            )
        }
    }
}