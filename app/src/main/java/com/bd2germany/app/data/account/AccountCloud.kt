package com.bd2germany.app.data.account

import com.bd2germany.app.domain.SyncRules.Remote
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

/** The account's copy of the synced data. An interface, so the sync logic can be tested without Firebase. */
interface AccountCloud {
    /** When each key was last written. */
    suspend fun times(uid: String): Map<String, Long>

    suspend fun read(uid: String, key: String): Remote?

    /**
     * Gives [decide] the account's current copy and writes what it returns (null = write nothing), as one
     * transaction, so a change from another device is never overwritten unseen. [decide] may run more than once.
     */
    suspend fun update(uid: String, key: String, decide: (Remote?) -> String?)
}

/** The published firestore.rules don't allow this key (yet). */
class RefusedException(cause: Throwable) : Exception(cause)

/** Same documents as the website: users/<uid>/data/<key> with { json, updatedAt }. */
class FirestoreCloud(private val db: FirebaseFirestore) : AccountCloud {
    private fun data(uid: String) = db.collection("users").document(uid).collection("data")

    override suspend fun times(uid: String): Map<String, Long> =
        data(uid).get(Source.SERVER).await().documents.mapNotNull { d -> d.remote()?.let { d.id to it.at } }.toMap()

    override suspend fun read(uid: String, key: String): Remote? = data(uid).document(key).get(Source.SERVER).await().remote()

    override suspend fun update(uid: String, key: String, decide: (Remote?) -> String?) {
        val ref = data(uid).document(key)
        try {
            db.runTransaction { t ->
                decide(t.get(ref).remote())?.let { t.set(ref, mapOf("json" to it, "updatedAt" to FieldValue.serverTimestamp())) }
                null
            }.await()
        } catch (e: FirebaseFirestoreException) {
            throw if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) RefusedException(e) else e
        }
    }

    private fun DocumentSnapshot.remote(): Remote? {
        val json = getString("json") ?: return null
        val at: Timestamp = getTimestamp("updatedAt") ?: return null
        return Remote(json, at.seconds * 1000 + at.nanoseconds / 1_000_000)
    }
}
