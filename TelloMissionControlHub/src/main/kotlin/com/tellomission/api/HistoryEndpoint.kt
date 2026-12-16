package com.tellomission.api

import com.tellomission.server.CommandHistoryManager
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpHandler
import kotlinx.serialization.encodeToString

class HistoryEndpoint(
    private val historyManager: CommandHistoryManager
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

            // Recuperamos el historial de comandos.
            val history = historyManager.getHistory()

            // Convertimos el historial a JSON.
            val response = JsonConfig.json.encodeToString(history)

            // Enviamos la respuesta.
            ApiResponse.sendJson(
                exchange,
                200,
                response
            )

        } catch (e: Exception) {

            println(
                "Error en HistoryEndpoint: ${e.message}"
            )

            ApiResponse.sendJson(
                exchange,
                500,
                """{"error":"Internal server error"}"""
            )
        }
    }
}
