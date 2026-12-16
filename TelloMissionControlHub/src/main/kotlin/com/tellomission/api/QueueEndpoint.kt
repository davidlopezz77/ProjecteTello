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

            // Consultamos el estado de la cola y del piloto activo.
            val response = runBlocking {

                val activePilot = controlManager.getActivePilot()

                val waitingClients = queueManager.getWaitingClients()

                JsonObject(
                    mapOf(
                        "activePilot" to (
                                activePilot?.let {
                                    JsonPrimitive(it)
                                } ?: JsonNull
                                ),

                        "waitingClients" to JsonArray(
                            waitingClients.map {
                                JsonPrimitive(it)
                            }
                        )
                    )
                )
            }

            // Enviamos la respuesta JSON.
            ApiResponse.sendJson(
                exchange,
                200,
                response.toString()
            )

        } catch (e: Exception) {

            println(
                "Error en QueueEndpoint: ${e.message}"
            )

            ApiResponse.sendJson(
                exchange,
                500,
                """{"error":"Internal server error"}"""
            )
        }
    }
}