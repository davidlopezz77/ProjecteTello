package com.tellomission.api

import com.sun.net.httpserver.HttpExchange

object ApiResponse {

    fun sendJson(
        exchange: HttpExchange,
        statusCode: Int,
        body: String
    ) {
        val response = body.toByteArray(Charsets.UTF_8)

        exchange.responseHeaders.set(
            "Content-Type",
            "application/json; charset=UTF-8"
        )

        exchange.sendResponseHeaders(statusCode, response.size.toLong())

        exchange.responseBody.use { output ->
            output.write(response)
        }
    }
}