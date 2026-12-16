
package com.tellomission.config

object TelloConfig {

    // CONFIGURACIÓN DEL DRON
    const val REAL_DRONE_IP = "192.168.10.1"
    const val SIMULATOR_IP = "127.0.0.1"

    // COMUNICACIÓN UDP
    const val COMMAND_PORT = 8889
    const val TELEMETRY_PORT = 8890

    // COMUNICACIÓN TCP
    const val TCP_SERVER_PORT = 9090

    // API REST
    const val HTTP_SERVER_PORT = 8080
    const val HTTP_HOST = "localhost"

    // TIEMPOS DE ESPERA
    const val SESSION_TIMEOUT_MILLIS = 60_000L
    const val DRONE_DETECTION_TIMEOUT_MILLIS = 2_000
    const val COMMAND_TIMEOUT_MILLIS = 10_000

    const val TELEMETRY_INTERVAL_MILLIS = 1_000L


    // COMANDOS DEL DRON
    const val SDK_ACTIVATION_COMMAND = "command"
    const val LAND_COMMAND = "land"

    // CERTIFICADOS TLS
    const val KEYSTORE_PATH = "../certificates/tello-server-new.p12"

    // RUTAS API REST
    const val API_BASE_PATH = "/api/v1"
    const val QUEUE_ENDPOINT = "$API_BASE_PATH/queue"
    const val HISTORY_ENDPOINT = "$API_BASE_PATH/history"
    const val TELEMETRY_ENDPOINT = "$API_BASE_PATH/telemetry"

    // WATCHDOG DE SEGURIDAD
    const val WATCHDOG_TIMEOUT_MILLIS = 5_000L
    const val WATCHDOG_CHECK_INTERVAL_MILLIS = 1_000L

    // PROCESO DEL SIMULADOR
    const val SIMULATOR_START_TIMEOUT_SECONDS = 5L
    const val SIMULATOR_STOP_TIMEOUT_SECONDS = 3L
}
