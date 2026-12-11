package com.tellomission.security

import java.io.File
import java.io.FileInputStream
import java.security.KeyStore
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext

class SslContextProvider(
    private val keyStoreFile: File,
    private val keyStorePassword: CharArray
) {

    fun createContext(): SSLContext {
        val keyStore = KeyStore.getInstance("PKCS12")

        FileInputStream(keyStoreFile).use { input ->
            keyStore.load(input, keyStorePassword)
        }

        val keyManagerFactory = KeyManagerFactory.getInstance(
            KeyManagerFactory.getDefaultAlgorithm()
        )

        keyManagerFactory.init(keyStore, keyStorePassword)

        val sslContext = SSLContext.getInstance("TLS")

        sslContext.init(
            keyManagerFactory.keyManagers,
            null,
            null
        )

        return sslContext
    }
}