package com.tellomission.client

import java.io.File
import java.io.FileInputStream
import java.security.KeyStore
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManagerFactory

class ClientSslContextProvider(
    private val trustStoreFile: File,
    private val trustStorePassword: CharArray
) {

    fun createContext(): SSLContext {

        // Cargar el TrustStore
        val trustStore = KeyStore.getInstance("PKCS12")

        FileInputStream(trustStoreFile).use { input ->
            trustStore.load(input, trustStorePassword)
        }

        // Configurar los certificados de confianza
        val trustManagerFactory = TrustManagerFactory.getInstance(
            TrustManagerFactory.getDefaultAlgorithm()
        )

        trustManagerFactory.init(trustStore)

        // Crear el contexto SSL del cliente
        val sslContext = SSLContext.getInstance("TLS")

        sslContext.init(
            null,
            trustManagerFactory.trustManagers,
            null
        )

        return sslContext
    }
}