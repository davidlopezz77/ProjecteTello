package com.tellomission.api

import com.sun.net.httpserver.HttpExchange

object ApiResponse {

    fun sendJson(
        exchange: HttpExchange,
        statusCode: Int,
        body: String
    ) {

        // Convertimos el contenido JSON a bytes UTF-8.
        val response = body.toByteArray(Charsets.UTF_8)

        try {

            // Indicamos que la respuesta contiene JSON.
            exchange.responseHeaders.set(
                "Content-Type",
                "application/json; charset=UTF-8"
            )

            // Evitamos que se almacenen respuestas antiguas en caché.
            exchange.responseHeaders.set(
                "Cache-Control",
                "no-store"
            )

            // Enviamos el código HTTP y el tamaño de la respuesta.
            exchange.sendResponseHeaders(
                statusCode,
                response.size.toLong()
            )

            // Escribimos el contenido y cerramos el flujo.
            exchange.responseBody.use { output ->
                output.write(response)
            }

        } finally {

            // Cerramos la conexión HTTP.
            exchange.close()
        }
    }
}