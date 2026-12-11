package com.tellomission.security

class AuthenticationManager(
    private val userRepository: UserRepository = UserRepository()
) {

    fun register(username: String, password: String): Boolean {
        val registered = userRepository.register(username, password)

        if (registered) {
            println("Usuario $username registrado correctamente.")
        } else {
            println("No se ha podido registrar el usuario $username.")
        }

        return registered
    }

    fun login(username: String, password: String): Boolean {
        val authenticated = userRepository.authenticate(username, password)

        if (authenticated) {
            println("Usuario $username autenticado correctamente.")
        } else {
            println("Error de autenticación para $username.")
        }

        return authenticated
    }
}