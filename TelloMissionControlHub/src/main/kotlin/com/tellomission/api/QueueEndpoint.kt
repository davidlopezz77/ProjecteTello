package com.tellomission.api

import com.tellomission.queue.FlightControlManager
import com.tellomission.queue.FlightQueueManager
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpHandler
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

class QueueEndpoint(
    private val queueManager: FlightQueueManager,
    private val controlManager: FlightControlManager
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
            val response = runBlocking {
                val activePilot = controlManager.getActivePilot()
                val waitingClients = queueManager.getWaitingClients()

                JsonObject(
                    mapOf(
                        "activePilot" to (
                                activePilot?.let { JsonPrimitive(it) } ?: JsonNull
                                ),
                        "waitingClients" to JsonArray(
                            waitingClients.map { JsonPrimitive(it) }
                        )
                    )
                )
            }

            ApiResponse.sendJson(exchange, 200, response.toString())

        } catch (e: Exception) {
            ApiResponse.sendJson(
                exchange,
                500,
                """{"error":"Internal server error"}"""
            )
        }
    }
}