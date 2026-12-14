package com.bd2germany.app.data.auth

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.authStore: DataStore<Preferences> by preferencesDataStore(name = "auth")

/**
 * Stores accounts on the device. Passwords are never saved in plain text:
 * each one is salted and hashed with PBKDF2 before it is written.
 */
class LocalAuthRepository(context: Context) : AuthRepository {

    private val store = context.applicationContext.authStore

    override val currentUser: Flow<User?> = store.data.map { prefs ->
        when (val session = prefs[SESSION_KEY]) {
            null -> null
            GUEST -> User(name = "Guest", email = "", isGuest = true)
            else -> prefs[userKey(session)]?.let { StoredUser.decode(it) }?.let { User(it.name, session) }
        }
    }

    override suspend fun register(name: String, email: String, password: String): AuthResult =
        withContext(Dispatchers.Default) {
            val normalized = email.trim().lowercase()
            val prefs = store.data.first()
            if (prefs[userKey(normalized)] != null) {
                return@withContext AuthResult.Error("An account with this email already exists. Try logging in.")
            }
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val stored = StoredUser(name.trim(), salt, hash(password, salt))
            store.edit {
                it[userKey(normalized)] = stored.encode()
                it[SESSION_KEY] = normalized
            }
            AuthResult.Success(User(stored.name, normalized))
        }

    override suspend fun login(email: String, password: String): AuthResult =
        withContext(Dispatchers.Default) {
            val normalized = email.trim().lowercase()
            val stored = store.data.first()[userKey(normalized)]?.let { StoredUser.decode(it) }
                ?: return@withContext AuthResult.Error("No account found for this email. Please register first.")
            if (!MessageDigest.isEqual(hash(password, stored.salt), stored.hash)) {
                return@withContext AuthResult.Error("Wrong password. Please try again.")
            }
            store.edit { it[SESSION_KEY] = normalized }
            AuthResult.Success(User(stored.name, normalized))
        }

    override suspend fun continueAsGuest(): AuthResult {
        store.edit { it[SESSION_KEY] = GUEST }
        return AuthResult.Success(User(name = "Guest", email = "", isGuest = true))
    }

    override suspend fun logout() {
        store.edit { it.remove(SESSION_KEY) }
    }

    private fun hash(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    private class StoredUser(val name: String, val salt: ByteArray, val hash: ByteArray) {
        fun encode(): String = listOf(
            Base64.getEncoder().encodeToString(name.toByteArray()),
            Base64.getEncoder().encodeToString(salt),
            Base64.getEncoder().encodeToString(hash),
        ).joinToString(SEP)

        companion object {
            fun decode(raw: String): StoredUser? {
                val parts = raw.split(SEP)
                if (parts.size != 3) return null
                val d = Base64.getDecoder()
                return StoredUser(String(d.decode(parts[0])), d.decode(parts[1]), d.decode(parts[2]))
            }
        }
    }

    private companion object {
        val SESSION_KEY = stringPreferencesKey("session")
        const val GUEST = "__guest__"
        const val SEP = "."
        const val ITERATIONS = 120_000
        const val KEY_BITS = 256
        fun userKey(email: String) = stringPreferencesKey("user:$email")
    }
}
