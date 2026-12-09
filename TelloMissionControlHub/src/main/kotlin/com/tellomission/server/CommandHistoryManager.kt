package com.tellomission.server

import com.tellomission.model.CommandHistoryEntry

class CommandHistoryManager {

    private val history = mutableListOf<CommandHistoryEntry>()
    private val lock = Any()

    fun addEntry(entry: CommandHistoryEntry) {
        synchronized(lock) {
            history.add(entry)
        }

        println("Orden registrada: ${entry.command}")
    }

    fun getHistory(): List<CommandHistoryEntry> {
        return synchronized(lock) {
            history.toList()
        }
    }

    fun clearHistory() {
        synchronized(lock) {
            history.clear()
        }

        println("Historial de órdenes eliminado.")
    }
}