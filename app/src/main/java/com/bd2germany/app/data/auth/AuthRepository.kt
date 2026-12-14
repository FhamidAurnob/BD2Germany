package com.bd2germany.app.data.auth

import kotlinx.coroutines.flow.Flow

data class User(
    val name: String,
    val email: String,
    val isGuest: Boolean = false,
)

sealed interface AuthResult {
    data class Success(val user: User) : AuthResult
    data class Error(val message: String) : AuthResult
}

/**
 * Sign-in contract used by the UI. The pilot ships with [LocalAuthRepository]
 * (accounts saved on the phone only). A Firebase-backed implementation can
 * replace it later without touching any screen.
 */
interface AuthRepository {
    val currentUser: Flow<User?>
    suspend fun register(name: String, email: String, password: String): AuthResult
    suspend fun login(email: String, password: String): AuthResult
    suspend fun continueAsGuest(): AuthResult
    suspend fun logout()
}
