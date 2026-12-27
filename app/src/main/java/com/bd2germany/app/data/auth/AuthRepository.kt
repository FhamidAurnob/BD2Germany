package com.bd2germany.app.data.auth

import android.app.Activity
import kotlinx.coroutines.flow.Flow

data class User(
    val name: String,
    val email: String,
    val isGuest: Boolean = false,
    /** Set for an online account, whose data is synced. Null for guests and for accounts made before version 0.6. */
    val uid: String? = null,
    /** The account has a password (it may have Google sign-in too). */
    val hasPassword: Boolean = false,
    val emailVerified: Boolean = false,
)

sealed interface AuthResult {
    data class Success(val user: User) : AuthResult
    data class Error(val message: String) : AuthResult

    /** The student closed the Google window; nothing to report. */
    data object Cancelled : AuthResult
}

/** Sign-in contract used by the UI. */
interface AuthRepository {
    val currentUser: Flow<User?>
    suspend fun register(name: String, email: String, password: String): AuthResult
    suspend fun login(email: String, password: String): AuthResult

    /** [activity] is needed because Google shows its own window on top of it. */
    suspend fun loginWithGoogle(activity: Activity): AuthResult
    suspend fun continueAsGuest(): AuthResult

    /** Null when the email is on its way, otherwise what went wrong. */
    suspend fun sendPasswordReset(email: String): String?
    suspend fun logout()
}
