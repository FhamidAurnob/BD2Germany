package com.bd2germany.app.data.account

import kotlinx.coroutines.flow.Flow

/** One kind of saved data that can follow the student to other devices, as JSON text. */
interface SyncedStore {
    /** Its name in the account, one of SyncRules.KEYS. */
    val key: String

    /** The current value and every later change; null while the student has never saved anything here. */
    val json: Flow<String?>

    /**
     * Stores [new] (null = forget everything) in one step, but only if the current value still equals
     * [expected] by content. Returns false, and changes nothing, if the student edited it meanwhile.
     */
    suspend fun swap(expected: String?, new: String?): Boolean
}
