package com.bd2germany.app.data.universities

import android.net.Uri
import com.bd2germany.app.data.remote.DataFiles
import com.bd2germany.app.data.programs.Program
import com.bd2germany.app.data.programs.ProgramRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class University(
    val id: String,
    val name: String,
    val city: String?,
    val state: String?,
    val type: String,
    val website: String,
    val domains: List<String>,
    /** Detailed programs from programs.json that belong to this university. */
    val programs: List<Program>,
) {
    val location: String get() = listOfNotNull(city, state).joinToString(", ").ifEmpty { "Germany" }
}

/**
 * Directory of German universities from assets/universities.json
 * (Hipolabs list, MIT License; cities from GeoNames, CC BY 4.0).
 * Programs are linked to a university when their website shares its domain.
 */
class UniversityRepository(private val programs: ProgramRepository, private val dataFiles: DataFiles) {
    private val mutex = Mutex()
    private var cache: List<University>? = null

    suspend fun all(): List<University> = mutex.withLock {
        cache ?: load().also { cache = it }
    }

    suspend fun byId(id: String): University? = all().firstOrNull { it.id == id }

    suspend fun invalidate() = mutex.withLock { cache = null }

    private suspend fun load(): List<University> {
        val allPrograms = programs.all()
        return withContext(Dispatchers.IO) { dataFiles.load(FILE) { parse(it, allPrograms) } }
    }

    companion object {
        const val FILE = "universities.json"

        /** Parses universities.json; throws if the file is broken. */
        fun parse(text: String, allPrograms: List<Program>): List<University> {
            val arr = JSONObject(text).getJSONArray("universities")
            // Once per programme: reading a web address is slow, and there are thousands of pairs.
            val programHosts = allPrograms.map { host(it.website) to it }
            return List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val website = o.getString("website")
                val domains = o.getJSONArray("domains").let { d -> List(d.length()) { d.getString(it) } }
                val hosts = (domains + host(website)).filter { it.isNotEmpty() }.toSet()
                University(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    city = if (o.isNull("city")) null else o.getString("city"),
                    state = if (o.isNull("state")) null else o.getString("state"),
                    type = o.getString("type"),
                    website = website,
                    domains = domains,
                    programs = programHosts.filter { it.first in hosts }.map { it.second },
                )
            }
        }

        fun host(url: String): String {
            val h = Uri.parse(if ("//" in url) url else "https://$url").host?.lowercase() ?: return ""
            return h.removePrefix("www.")
        }
    }
}
