package com.bd2germany.app.data.map

import androidx.annotation.DrawableRes
import com.bd2germany.app.R
import com.bd2germany.app.data.remote.DataFiles
import com.bd2germany.app.data.universities.University
import com.bd2germany.app.data.universities.UniversityRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class PlaceCategory(val label: String, @DrawableRes val icon: Int) {
    CITY("Cities & universities", R.drawable.ic_map_university),
    OFFICE("Embassies & offices", R.drawable.ic_map_office),
    AIRPORT("Airports", R.drawable.ic_map_airport),
    STATION("Main stations", R.drawable.ic_map_station),
}

data class MapCity(
    val name: String,
    val state: String,
    val lat: Double,
    val lon: Double,
    val population: Int,
    /** Rough monthly rent for a room in a shared flat, in euros (null if unknown). */
    val rent: Int?,
    val about: String?,
    val universities: List<University>,
)

data class MapPlace(
    val id: String,
    val category: PlaceCategory,
    val name: String,
    val city: String,
    val lat: Double,
    val lon: Double,
    val address: String?,
    val website: String?,
    val details: String?,
)

data class GermanyMap(
    val cities: List<MapCity>,
    val places: List<MapPlace>,
    /** University id to the name of its city on the map. */
    val universityCity: Map<String, String>,
    val note: String,
    val attribution: String,
) {
    val cityByName: Map<String, MapCity> = cities.associateBy { it.name }
    fun cityOf(university: University): MapCity? = universityCity[university.id]?.let { cityByName[it] }
}

/** Monthly costs besides rent (food, health insurance, phone, transport); a rough figure. */
const val OTHER_MONTHLY_COSTS = 550

/**
 * Map data from assets/map.json (built by tools/build_map_data.py): city
 * coordinates from GeoNames (CC BY 4.0) and curated student places.
 * University pins sit on the city centre, not on the exact campus.
 */
class MapRepository(private val universities: UniversityRepository, private val dataFiles: DataFiles) {
    private val mutex = Mutex()
    private var cache: GermanyMap? = null

    suspend fun load(): GermanyMap = mutex.withLock { cache ?: read().also { cache = it } }

    suspend fun invalidate() = mutex.withLock { cache = null }

    private suspend fun read(): GermanyMap {
        val unis = universities.all()
        return withContext(Dispatchers.IO) { dataFiles.load(FILE) { parse(it, unis) } }
    }

    companion object {
        const val FILE = "map.json"

        /** Parses map.json; throws if the file is broken. */
        fun parse(text: String, unis: List<University>): GermanyMap {
            val root = JSONObject(text)
            val uniCityJson = root.getJSONObject("universityCity")
            val uniCity = uniCityJson.keys().asSequence().associateWith { uniCityJson.getString(it) }
            val unisByCity = unis.filter { it.id in uniCity }.groupBy { uniCity.getValue(it.id) }

            val citiesJson = root.getJSONArray("cities")
            val cities = List(citiesJson.length()) { i ->
                val o = citiesJson.getJSONObject(i)
                val name = o.getString("name")
                MapCity(
                    name = name,
                    state = o.optString("state"),
                    lat = o.getDouble("lat"),
                    lon = o.getDouble("lon"),
                    population = o.optInt("population"),
                    rent = if (o.has("rent")) o.getInt("rent") else null,
                    about = if (o.has("about")) o.getString("about") else null,
                    universities = unisByCity[name].orEmpty().sortedBy { it.name },
                )
            }.filter { it.universities.isNotEmpty() || it.rent != null }

            val placesJson = root.getJSONArray("places")
            val places = List(placesJson.length()) { i ->
                val o = placesJson.getJSONObject(i)
                MapPlace(
                    id = o.getString("id"),
                    category = PlaceCategory.valueOf(o.getString("category").uppercase()),
                    name = o.getString("name"),
                    city = o.getString("city"),
                    lat = o.getDouble("lat"),
                    lon = o.getDouble("lon"),
                    address = o.optString("address").ifEmpty { null },
                    website = o.optString("website").ifEmpty { null },
                    details = o.optString("details").ifEmpty { null },
                )
            }
            return GermanyMap(cities, places, uniCity, root.optString("note"), root.optString("attribution"))
        }
    }
}
