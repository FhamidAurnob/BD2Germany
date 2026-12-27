package com.bd2germany.app.data.auth

import android.app.Activity
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.bd2germany.app.data.account.AccountSync
import com.bd2germany.app.data.account.FirebaseSetup
import com.bd2germany.app.domain.ReminderPlan
import com.bd2germany.app.domain.SyncRules
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.tasks.await

/** Google and email accounts, the same ones as on the website, plus guest mode from [local]. */
class OnlineAuthRepository(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore,
    private val local: LocalAuthRepository,
    private val sync: AccountSync,
) : AuthRepository {

    /** Firebase does not announce changes such as a confirmed email address or a new name. */
    private val reloaded = MutableStateFlow(0)

    val onlineUser: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    override val currentUser: Flow<User?> = combine(onlineUser, local.currentUser, reloaded) { online, offline, _ -> online?.toUser() ?: offline }

    override suspend fun register(name: String, email: String, password: String) = attempt {
        val user = checkNotNull(auth.createUserWithEmailAndPassword(email.trim(), password).await().user)
        // The account exists now, so a failure here must not look like a failed registration.
        runCatching { user.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build()).await() }
        runCatching { user.sendEmailVerification().await() }
        user
    }

    override suspend fun login(email: String, password: String): AuthResult {
        val result = attempt { checkNotNull(auth.signInWithEmailAndPassword(email.trim(), password).await().user) }
        return if (result is AuthResult.Error && result.message == WRONG_LOGIN && local.matchesOldAccount(email, password)) AuthResult.Error(OLD_ACCOUNT) else result
    }

    override suspend fun loginWithGoogle(activity: Activity) = attempt { checkNotNull(auth.signInWithCredential(googleCredential(activity)).await().user) }

    override suspend fun continueAsGuest(): AuthResult = AuthResult.Success(local.continueAsGuest())

    override suspend fun sendPasswordReset(email: String): String? = problem {
        try {
            auth.sendPasswordResetEmail(email.trim()).await()
        } catch (e: FirebaseAuthException) {
            // Same message whether or not the account exists, so nobody can probe for emails.
            if (e.errorCode != "ERROR_USER_NOT_FOUND") throw e
        }
    }

    /** Leaves a guest session or an old account on this phone. The saved data stays on the phone. */
    override suspend fun logout() = local.logout()

    /** Signs out and removes the synced data from this phone, unless something is not in the account yet. */
    suspend fun signOut(): String? {
        if (!sync.sync(pull = false)) return "Your latest changes aren't saved to your account yet. Connect to the internet and try again."
        sync.clearLocal()
        local.logout()
        auth.signOut()
        return null
    }

    suspend fun reload(): String? = problem {
        auth.currentUser?.reload()?.await()
        reloaded.value++
    }

    suspend fun sendVerification(): String? = problem { auth.currentUser?.sendEmailVerification()?.await() }

    // ---- Reminder emails (tools/reminders on GitHub sends them)

    private fun reminderSettings(uid: String) = db.collection("users").document(uid).collection("settings").document("reminders")

    /** Null when it can't be read, for example without internet. */
    suspend fun reminderEmails(uid: String): Boolean? = runCatching { reminderSettings(uid).get(Source.SERVER).await().getBoolean("email") == true }
        .onFailure { if (it is CancellationException) throw it }.getOrNull()

    suspend fun setReminderEmails(uid: String, on: Boolean): String? = problem {
        reminderSettings(uid).set(mapOf("email" to on, "daysBefore" to ReminderPlan.LEAD_DAYS)).await()
    }

    /**
     * Erases the account and everything in it. The phone keeps its copy and the student goes on as a guest.
     * [password] confirms it for email accounts; Google asks by itself.
     */
    suspend fun deleteAccount(activity: Activity, password: String?): String? {
        val problem = problem { erase(activity, password) }
        return if (problem == WRONG_LOGIN) "That password is not right." else problem
    }

    private suspend fun erase(activity: Activity, password: String?) {
        val user = checkNotNull(auth.currentUser)
        // Confirm first: otherwise the data could be erased while the account itself is refused.
        user.reauthenticate(if (password != null) EmailAuthProvider.getCredential(user.email.orEmpty(), password) else googleCredential(activity)).await()
        sync.stop()
        val mine = db.collection("corrections").whereEqualTo("uid", user.uid).get(Source.SERVER).await()
        val batch = db.batch()
        SyncRules.KEYS.forEach { batch.delete(db.collection("users").document(user.uid).collection("data").document(it)) }
        batch.delete(reminderSettings(user.uid))
        mine.documents.forEach { batch.delete(it.reference) }
        batch.commit().await()
        local.continueAsGuest()
        user.delete().await()
    }

    private suspend fun googleCredential(activity: Activity): AuthCredential {
        val request = GetCredentialRequest.Builder().addCredentialOption(GetSignInWithGoogleOption.Builder(FirebaseSetup.GOOGLE_CLIENT_ID).build()).build()
        val credential = CredentialManager.create(activity).getCredential(activity, request).credential
        check(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
        return GoogleAuthProvider.getCredential(GoogleIdTokenCredential.createFrom(credential.data).idToken, null)
    }

    private suspend fun attempt(signIn: suspend () -> FirebaseUser): AuthResult = try {
        val user = signIn().toUser()
        local.logout() // a guest session must not come back after signing out
        AuthResult.Success(user)
    } catch (e: GetCredentialCancellationException) {
        AuthResult.Cancelled
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AuthResult.Error(message(e))
    }

    private suspend fun problem(action: suspend () -> Unit): String? = try {
        action()
        null
    } catch (e: GetCredentialCancellationException) {
        "Cancelled. Nothing was changed."
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        message(e)
    }

    private fun message(e: Exception): String {
        Log.w("Account", "Account action failed", e)
        return when (e) {
            is FirebaseNetworkException -> "No connection. Check your internet and try again."
            is FirebaseTooManyRequestsException -> "Too many tries. Wait a few minutes, then try again."
            is NoCredentialException -> "No Google account was found. Add one in your phone's settings, or use your email."
            is GetCredentialException -> "Google sign-in didn't work on this phone. Try again, or use your email."
            is FirebaseAuthException -> when (e.errorCode) {
                "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND", "ERROR_INVALID_LOGIN_CREDENTIALS" -> WRONG_LOGIN
                "ERROR_EMAIL_ALREADY_IN_USE" -> "There is already an account with that email. Log in instead, or use Google if you signed up that way."
                "ERROR_WEAK_PASSWORD" -> "Choose a stronger password."
                "ERROR_INVALID_EMAIL" -> "Check the email address."
                "ERROR_USER_DISABLED" -> "This account has been turned off."
                else -> FAILED
            }
            else -> FAILED
        }
    }

    private fun FirebaseUser.toUser() = User(
        name = displayName?.ifBlank { null } ?: email.orEmpty().substringBefore('@'),
        email = email.orEmpty(),
        uid = uid,
        hasPassword = providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID },
        emailVerified = isEmailVerified,
    )

    private companion object {
        const val WRONG_LOGIN = "That email and password do not match an account. If you signed up with Google, use the Google button."
        const val OLD_ACCOUNT = "This account was saved only on this phone. Tap Register and create an online account with the same email. Everything you saved is still here and will be added to it."
        const val FAILED = "That did not work. Try again in a moment."
    }
}
