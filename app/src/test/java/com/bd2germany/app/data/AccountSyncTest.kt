package com.bd2germany.app.data

import com.bd2germany.app.data.account.AccountCloud
import com.bd2germany.app.data.account.AccountSync
import com.bd2germany.app.data.account.SyncMeta
import com.bd2germany.app.data.account.SyncStatus
import com.bd2germany.app.data.account.SyncedStore
import com.bd2germany.app.data.reminders.Reminder
import com.bd2germany.app.data.reminders.ReminderRepository
import com.bd2germany.app.domain.SyncRules
import com.bd2germany.app.domain.SyncRules.Remote
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.time.LocalDate

class AccountSyncTest {
    private class Store(override val key: String) : SyncedStore {
        override val json = MutableStateFlow<String?>(null)
        override suspend fun swap(expected: String?, new: String?): Boolean {
            if (SyncRules.canonical(json.value) != SyncRules.canonical(expected)) return false
            json.value = new
            return true
        }
    }

    private class Meta : SyncMeta {
        var state: SyncMeta.State? = null
        override fun load() = state
        override fun save(state: SyncMeta.State?) { this.state = state }
    }

    private class Cloud : AccountCloud {
        val docs = mutableMapOf<String, Remote>()
        var time = 1L
        var online = true
        var beforeWrite: () -> Unit = {}
        fun put(uid: String, key: String, json: String) { docs["$uid/$key"] = Remote(json, ++time) }
        override suspend fun times(uid: String): Map<String, Long> {
            if (!online) throw IOException("offline")
            return docs.filterKeys { it.startsWith("$uid/") }.map { it.key.substringAfter('/') to it.value.at }.toMap()
        }
        override suspend fun read(uid: String, key: String) = docs["$uid/$key"]
        override suspend fun update(uid: String, key: String, decide: (Remote?) -> String?) {
            if (!online) throw IOException("offline")
            decide(docs["$uid/$key"])?.let { put(uid, key, it) }
            beforeWrite()
        }
    }

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val saved = Store("saved")
    private val apps = Store("apps")
    private val meta = Meta()
    private val cloud = Cloud()
    private fun phone() = AccountSync(listOf(saved, apps), meta, cloud, scope)

    @After fun stop() = scope.cancel()

    @Test fun `first sign-in adds what is on the phone to the account`() {
        saved.json.value = """["b","a"]"""
        cloud.put("me", "saved", """["c"]""")
        phone().onUser("me")
        assertEquals(setOf("a", "b", "c"), SyncRules.strings(cloud.docs["me/saved"]!!.json).toSet())
        assertEquals(SyncRules.canonical(cloud.docs["me/saved"]!!.json), SyncRules.canonical(saved.json.value))
        assertNull("nothing saved, nothing sent", cloud.docs["me/apps"])
    }

    @Test fun `a change on the website arrives, including removals`() = runBlocking {
        saved.json.value = """["a","b"]"""
        val sync = phone().also { it.onUser("me") }
        cloud.put("me", "saved", """["a"]""")
        assertTrue(sync.sync(pull = true))
        assertEquals("""["a"]""", saved.json.value)
        val writes = cloud.time
        sync.sync(pull = true)
        assertEquals("nothing new, nothing written", writes, cloud.time)
    }

    @Test fun `a removal here is sent, also when the app was closed before syncing`() = runBlocking {
        saved.json.value = """["a","b"]"""
        phone().onUser("me")
        saved.json.value = """["a"]"""
        phone().onUser("me") // the app starts again
        assertEquals("""["a"]""", cloud.docs["me/saved"]!!.json)
    }

    @Test fun `an edit made while syncing is not lost`() = runBlocking {
        saved.json.value = """["a"]"""
        val sync = phone().also { it.onUser("me") }
        cloud.put("me", "saved", """["a","web"]""")
        cloud.beforeWrite = { cloud.beforeWrite = {}; saved.json.value = """["a","phone"]""" }
        assertFalse(sync.sync(pull = true))
        assertTrue(sync.sync(pull = true))
        assertEquals("""["a","phone","web"]""", SyncRules.canonical(cloud.docs["me/saved"]!!.json))
        assertEquals("""["a","phone","web"]""", SyncRules.canonical(saved.json.value))
    }

    @Test fun `offline changes wait`() = runBlocking {
        val sync = phone().also { it.onUser("me") }
        cloud.online = false
        saved.json.value = """["a"]"""
        assertFalse(sync.sync(pull = false))
        assertEquals(SyncStatus.Offline, sync.status.value)
        cloud.online = true
        assertTrue(sync.sync(pull = false))
        assertEquals("""["a"]""", cloud.docs["me/saved"]!!.json)
    }

    @Test fun `another person's data does not flow into this account`() {
        saved.json.value = """["mine"]"""
        val sync = phone().also { it.onUser("me") }
        sync.onUser(null)
        sync.onUser("friend")
        assertNull(cloud.docs["friend/saved"])
        assertNull(saved.json.value)
        assertEquals("""["mine"]""", cloud.docs["me/saved"]!!.json)
    }

    @Test fun `merging follows the website's rules`() {
        assertEquals("""["a","b","c"]""", SyncRules.merge("saved", """["a","b"]""", """["a","c"]"""))
        assertEquals(
            SyncRules.canonical("""[{"id":"1","s":"new"},{"id":"2"}]"""),
            SyncRules.canonical(SyncRules.merge("apps", """[{"id":"1","s":"old"},{"id":"2"}]""", """[{"id":"1","s":"new"}]""")),
        )
        assertEquals("""{"ielts":7,"work":1}""", SyncRules.canonical(SyncRules.merge("profile", """{"ielts":6,"work":1}""", """{"ielts":7}""")))
    }

    @Test fun `the access rules and the website use the same keys`() {
        fun names(file: String, list: Regex) = Regex("\\w+").findAll(list.find(File("../$file").readText())!!.groupValues[1]).map { it.value }.toSet()
        assertEquals(SyncRules.KEYS.toSet(), names("firebase/firestore.rules", Regex("""key in \[([^\]]+)]""")))
        assertEquals(SyncRules.KEYS.toSet(), names("docs/js/sync.js", Regex("""SYNC_KEYS = \[([^\]]+)]""")))
    }

    @Test fun `reminders keep the website's format`() {
        val deadline = """[{"key":"tum-x|Winter2027|2027-07-15","title":"X, TUM","date":"2027-07-15","via":"uni-assist","url":"https://tum.de","expected":true}]"""
        assertEquals(SyncRules.canonical(deadline), SyncRules.canonical(ReminderRepository.toSync(ReminderRepository.fromSync(deadline))))
        val own = """[{"id":"1798","text":"Book IELTS","date":"2027-02-01"}]"""
        val read = ReminderRepository.fromSync(own)
        assertEquals(listOf(Reminder("own|1798", "Book IELTS", LocalDate.of(2027, 2, 1))), read)
        assertEquals(SyncRules.canonical(own), SyncRules.canonical(ReminderRepository.toSync(read)))
        // Keys written by app version 0.5.5 become the website's.
        assertEquals("tum-x|Winter2027|2027-07-15", ReminderRepository.fromSync(deadline.replace("Winter2027", "Winter 2027")).single().key)
    }
}
