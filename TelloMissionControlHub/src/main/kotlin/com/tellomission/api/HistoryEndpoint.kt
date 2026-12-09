package com.tellomission.api

import com.tellomission.server.CommandHistoryManager
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpHandler
import kotlinx.serialization.encodeToString

class HistoryEndpoint(
    private val historyManager: CommandHistoryManager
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
            val history = historyManager.getHistory()

            val response = JsonConfig.json.encodeToString(history)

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
