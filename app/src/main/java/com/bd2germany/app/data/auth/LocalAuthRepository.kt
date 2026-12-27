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
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.authStore: DataStore<Preferences> by preferencesDataStore(name = "auth")

/**
 * Guest mode, and the accounts that existed only on the phone up to version 0.5.5. No new ones are made:
 * students who are still signed in to one stay in the app until they create an online account.
 * Old passwords were salted and hashed with PBKDF2, never saved in plain text.
 */
class LocalAuthRepository(context: Context) {

    private val store = context.applicationContext.authStore

    val currentUser: Flow<User?> = store.data.map { prefs ->
        when (val session = prefs[SESSION_KEY]) {
            null -> null
            GUEST -> User(name = "Guest", email = "", isGuest = true)
            else -> prefs[userKey(session)]?.let { StoredUser.decode(it) }?.let { User(it.name, session) }
        }
    }

    /** True if [email] and [password] belong to an old account on this phone. */
    suspend fun matchesOldAccount(email: String, password: String): Boolean = withContext(Dispatchers.Default) {
        val stored = store.data.first()[userKey(email.trim().lowercase())]?.let { StoredUser.decode(it) } ?: return@withContext false
        MessageDigest.isEqual(hash(password, stored.salt), stored.hash)
    }

    suspend fun continueAsGuest(): User {
        store.edit { it[SESSION_KEY] = GUEST }
        return User(name = "Guest", email = "", isGuest = true)
    }

    suspend fun logout() {
        store.edit { it.remove(SESSION_KEY) }
    }

    private fun hash(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    private class StoredUser(val name: String, val salt: ByteArray, val hash: ByteArray) {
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
