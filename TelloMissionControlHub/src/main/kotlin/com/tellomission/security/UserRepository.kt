
package com.tellomission.security

import com.tellomission.api.JsonConfig
import com.tellomission.model.UserAccount
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.File
import java.util.Base64

class UserRepository(
    private val file: File = File("users.json")
) {

    private val users = mutableListOf<UserAccount>()

    init {
        loadUsers()
    }

    @Synchronized
    fun register(username: String, password: String): Boolean {

        if (username.isBlank() || password.isBlank()) return false

        if (users.any { it.username == username }) return false

        val salt = PasswordHasher.generateSalt()
        val hash = PasswordHasher.hashPassword(password, salt)

        val user = UserAccount(
            username = username,
            salt = Base64.getEncoder().encodeToString(salt),
            passwordHash = Base64.getEncoder().encodeToString(hash)
        )

        users.add(user)

        // Si falla el guardado, cancelar el registro.
        if (!saveUsers()) {
            users.remove(user)
            return false
        }

        return true
    }

    @Synchronized
    fun authenticate(username: String, password: String): Boolean {

        val user = users.find { it.username == username }
            ?: return false

        val salt = Base64.getDecoder().decode(user.salt)
        val expectedHash = Base64.getDecoder().decode(user.passwordHash)

        return PasswordHasher.verifyPassword(
            password,
            salt,
            expectedHash
        )
    }

    private fun loadUsers() {

        if (!file.exists()) return

        try {
            val content = file.readText()

            val loadedUsers = JsonConfig.json.decodeFromString<List<UserAccount>>(
                content
            )

            users.addAll(loadedUsers)

            println("Usuarios cargados correctamente: ${users.size}")

        } catch (e: Exception) {
            println("Error al cargar los usuarios: ${e.message}")
        }
    }

    private fun saveUsers(): Boolean {

        return try {
            file.writeText(JsonConfig.json.encodeToString(users))
            true

        } catch (e: Exception) {
            println("Error al guardar los usuarios: ${e.message}")
            false
        }
    }
}
