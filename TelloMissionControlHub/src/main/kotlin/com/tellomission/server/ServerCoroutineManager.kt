package com.tellomission.server

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class ServerCoroutineManager {

    private val job = SupervisorJob()

    private val scope = CoroutineScope(
        job + Dispatchers.IO
    )

    fun launchTask(
        task: suspend CoroutineScope.() -> Unit
    ) {
        scope.launch {
            task()
        }
    }

    fun stop() {
        println("Deteniendo corrutinas del servidor...")
        scope.cancel()
        println("Corrutinas detenidas.")
    }
}
