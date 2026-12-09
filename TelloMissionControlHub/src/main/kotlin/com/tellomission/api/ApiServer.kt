package com.tellomission.api

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress

class ApiServer(
    private val port: Int = 8080
) {

    private var server: HttpServer? = null

    fun start() {
        if (server != null) {
            println("El servidor API ya está iniciado.")
            return
        }

        server = HttpServer.create(
            InetSocketAddress(port),
            0
        )

        server?.start()

        println("Servidor API iniciado en http://localhost:$port")
    }

    fun stop() {
        server?.stop(0)
        server = null

        println("Servidor API detenido.")
    }
}