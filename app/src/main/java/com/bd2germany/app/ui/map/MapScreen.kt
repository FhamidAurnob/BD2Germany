package com.bd2germany.app.ui.map

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.R
import com.bd2germany.app.data.map.GermanyMap
import com.bd2germany.app.data.map.MapCity
import com.bd2germany.app.data.map.MapPlace
import com.bd2germany.app.data.map.OTHER_MONTHLY_COSTS
import com.bd2germany.app.data.map.PlaceCategory
import com.bd2germany.app.data.universities.University
import com.bd2germany.app.domain.Geo
import com.bd2germany.app.ui.components.ScreenScaffold
import com.bd2germany.app.ui.theme.Danger
import com.bd2germany.app.ui.theme.Good
import com.bd2germany.app.ui.theme.InkMuted
import com.bd2germany.app.ui.theme.LightPalette
import com.bd2germany.app.ui.theme.OnPrimary
import com.bd2germany.app.ui.theme.Outline
import com.bd2germany.app.ui.theme.Primary
import com.bd2germany.app.ui.theme.PrimarySoft
import kotlinx.coroutines.delay
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay

/** What the detail panel shows. Encoded as "city/Name", "uni/id" or "place/id". */
private sealed interface Selection {
    data class City(val name: String) : Selection
    data class Uni(val id: String) : Selection
    data class Place(val id: String) : Selection

    companion object {
        fun parse(s: String?): Selection? {
            val kind = s?.substringBefore('/') ?: return null
            val id = s.substringAfter('/', "").ifEmpty { return null }
            return when (kind) {
                "city" -> City(id)
                "uni" -> Uni(id)
                "place" -> Place(id)
                else -> null
            }
        }
    }
}

private data class Service(val query: String, val label: String)

// Things students look for after arrival; each opens a map search around the city.
private val SERVICES = listOf(
    Service("Ausländerbehörde", "Ausländerbehörde"),
    Service("Bürgeramt", "Bürgeramt"),
    Service("Studierendenwerk", "Studierendenwerk"),
    Service("Halal food", "Halal food"),
    Service("Asia Shop", "Asian grocery"),
    Service("Moschee", "Mosque"),
)

private val GERMANY = BoundingBox(55.1, 15.1, 47.2, 5.8)

private fun mapsSearch(query: String, lat: Double, lon: Double) =
    "https://www.google.com/maps/search/${Uri.encode(query)}/@$lat,$lon,13z"

/** Public transport route (bus, tram, U-Bahn, S-Bahn, train) from the student's position. */
private fun transitDirections(destination: String, from: GeoPoint?) =
    "https://www.google.com/maps/dir/?api=1" +
        (from?.let { "&origin=${it.latitude},${it.longitude}" } ?: "") +
        "&destination=${Uri.encode(destination)}&travelmode=transit"

private const val DB_URL = "https://int.bahn.de/en"

/** ÖPNVKarte: OpenStreetMap style that highlights bus, tram, U-Bahn, S-Bahn and train lines (CC BY-SA, memomaps.de). */
private val TRANSIT_TILES = XYTileSource(
    "OePNVKarte", 0, 18, 256, ".png",
    arrayOf("https://tile.memomaps.de/tilegen/"),
    "© memomaps.de (CC BY-SA), © OpenStreetMap contributors",
)

/**
 * Interactive map of Germany: cities with their universities, student places
 * (embassy, offices, airports, stations), the student's GPS position, nearest
 * universities and a "student cities" list with a rent-budget filter.
 * Tiles: © OpenStreetMap contributors, via osmdroid (free, no API key).
 */
@Composable
fun MapScreen(
    onBack: () -> Unit,
    onOpenUniversity: (String) -> Unit,
    target: String? = null,
    onOpenGuide: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val app = context.applicationContext as BD2GermanyApplication
    val data by produceState<GermanyMap?>(initialValue = null) { value = app.mapRepository.load() }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var selection by remember { mutableStateOf(Selection.parse(target)) }
    var budget by rememberSaveable { mutableIntStateOf(0) }
    var transit by rememberSaveable { mutableStateOf(false) }
    var layers by remember { mutableStateOf(setOf(PlaceCategory.CITY, PlaceCategory.OFFICE, PlaceCategory.AIRPORT)) }
    var me by remember { mutableStateOf<GeoPoint?>(null) }
    var flyTo by remember { mutableStateOf<Pair<GeoPoint, Double>?>(null) }

    ScreenScaffold(title = "Germany map", subtitle = "Cities, universities & student places", onBack = onBack) {
        val d = data
        if (d == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Primary) }
            return@ScreenScaffold
        }
        TabRow(selectedTabIndex = tab, containerColor = Color.Transparent, contentColor = Primary) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Map") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Student cities") })
        }

        fun select(sel: Selection?, fly: Boolean = true) {
            selection = sel
            if (!fly || sel == null) return
            when (sel) {
                is Selection.City -> d.cityByName[sel.name]?.let { flyTo = GeoPoint(it.lat, it.lon) to 10.5 }
                is Selection.Uni -> d.universityCity[sel.id]?.let { d.cityByName[it] }?.let { flyTo = GeoPoint(it.lat, it.lon) to 11.5 }
                is Selection.Place -> d.places.firstOrNull { it.id == sel.id }?.let {
                    if (it.category !in layers) layers = layers + it.category
                    flyTo = GeoPoint(it.lat, it.lon) to 13.0
                }
            }
        }
        LaunchedEffect(Unit) { if (selection != null) select(selection) }

        when (tab) {
            0 -> MapTab(
                data = d, selection = selection, budget = budget, layers = layers, me = me, flyTo = flyTo,
                transit = transit,
                onTransit = { transit = it },
                onOpenGuide = onOpenGuide,
                onFlown = { flyTo = null },
                onSelect = { s, fly -> select(s, fly) },
                onLayers = { layers = it },
                onLocation = { me = it },
                onOpenUniversity = onOpenUniversity,
            )
            else -> CitiesTab(
                data = d, budget = budget, me = me,
                onBudget = { budget = it },
                onOpenCity = { tab = 0; select(Selection.City(it)) },
            )
        }
    }
}

@Composable
private fun MapTab(
    data: GermanyMap,
    selection: Selection?,
    budget: Int,
    layers: Set<PlaceCategory>,
    me: GeoPoint?,
    flyTo: Pair<GeoPoint, Double>?,
    transit: Boolean,
    onTransit: (Boolean) -> Unit,
    onOpenGuide: (String) -> Unit,
    onFlown: () -> Unit,
    onSelect: (Selection?, Boolean) -> Unit,
    onLayers: (Set<PlaceCategory>) -> Unit,
    onLocation: (GeoPoint?) -> Unit,
    onOpenUniversity: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showLabels by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var locating by remember { mutableStateOf(false) }

    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT)
            minZoomLevel = 4.0
            maxZoomLevel = 19.0
            isTilesScaledToDpi = true
            controller.setZoom(5.8)
            controller.setCenter(GeoPoint(51.16, 10.45))
        }
    }
    val locationOverlay = remember { MyLocationNewOverlay(GpsMyLocationProvider(context), mapView) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        val listener = object : MapListener {
            override fun onScroll(event: ScrollEvent?) = false
            override fun onZoom(event: ZoomEvent?): Boolean {
                showLabels = mapView.zoomLevelDouble >= 8.0
                return false
            }
        }
        mapView.addMapListener(listener)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.removeMapListener(listener)
            locationOverlay.disableMyLocation()
            mapView.onDetach()
        }
    }

    // Fit Germany once the view has a size (only when nothing is selected).
    LaunchedEffect(Unit) {
        if (selection == null) mapView.post { runCatching { mapView.zoomToBoundingBox(GERMANY, false, 24) } }
    }

    // (Re)build markers when data, filters or label mode change.
    LaunchedEffect(data, layers, budget, showLabels) {
        mapView.overlays.removeAll { it is Marker }
        if (PlaceCategory.CITY in layers) {
            data.cities.filter { it.universities.isNotEmpty() }.sortedBy { it.universities.size }.forEach { c ->
                val fits = budget == 0 || c.rent == null || c.rent <= budget
                mapView.overlays.add(Marker(mapView).apply {
                    position = GeoPoint(c.lat, c.lon)
                    icon = cityIcon(context, c, fits, showLabels)
                    setAnchor(Marker.ANCHOR_CENTER, if (showLabels) 0.3f else Marker.ANCHOR_CENTER)
                    title = c.name
                    setOnMarkerClickListener { _, _ -> onSelect(Selection.City(c.name), false); true }
                })
            }
        }
        data.places.filter { it.category in layers }.forEach { p ->
            mapView.overlays.add(Marker(mapView).apply {
                position = GeoPoint(p.lat, p.lon)
                icon = placeIcon(context, p.category)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                title = p.name
                setOnMarkerClickListener { _, _ -> onSelect(Selection.Place(p.id), false); true }
            })
        }
        // Keep the location dot on top.
        if (mapView.overlays.remove(locationOverlay)) mapView.overlays.add(locationOverlay)
        mapView.invalidate()
    }

    LaunchedEffect(transit) {
        mapView.setTileSource(if (transit) TRANSIT_TILES else TileSourceFactory.MAPNIK)
        if (transit && mapView.zoomLevelDouble < 11.0) {
            Toast.makeText(context, "Zoom in on a city to see its bus, tram and U-Bahn lines", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(flyTo) {
        val (point, zoom) = flyTo ?: return@LaunchedEffect
        delay(300)
        mapView.controller.animateTo(point, maxOf(zoom, mapView.zoomLevelDouble), 900L)
        onFlown()
    }

    // Follow the GPS position while location is on.
    LaunchedEffect(locating) {
        var first = true
        while (locating) {
            val loc = locationOverlay.myLocation
            if (loc != null) {
                onLocation(GeoPoint(loc.latitude, loc.longitude))
                if (first) {
                    first = false
                    val inGermany = loc.latitude in 47.0..55.5 && loc.longitude in 5.5..15.5
                    if (inGermany) mapView.controller.animateTo(loc, 11.0, 900L)
                    else Toast.makeText(context, "You are outside Germany, so distances are from where you are now.", Toast.LENGTH_LONG).show()
                }
            }
            delay(if (loc == null) 700 else 5000)
        }
    }

    fun startLocation() {
        if (!mapView.overlays.contains(locationOverlay)) mapView.overlays.add(locationOverlay)
        locationOverlay.enableMyLocation()
        locating = true
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) startLocation()
        else Toast.makeText(context, "Allow location access to see where you are on the map.", Toast.LENGTH_LONG).show()
    }
    val hasPermission = {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    Box(Modifier.fillMaxSize()) {
        // Clipped, because the map otherwise also draws over the page header.
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize().clipToBounds())

        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search a city, university or place") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, contentDescription = "Clear") }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            if (query.trim().length >= 2) {
                SearchResults(data, query.trim()) { sel ->
                    query = ""
                    onSelect(sel, true)
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
                    item {
                        FilterChip(
                            selected = transit,
                            onClick = { onTransit(!transit) },
                            label = { Text("Public transport lines") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                selectedContainerColor = Primary,
                                selectedLabelColor = OnPrimary,
                                selectedLeadingIconColor = OnPrimary,
                            ),
                        )
                    }
                    items(PlaceCategory.entries.toList()) { cat ->
                        val on = cat in layers
                        FilterChip(
                            selected = on,
                            onClick = { onLayers(if (on) layers - cat else layers + cat) },
                            label = { Text(cat.label) },
                            leadingIcon = { Icon(painterResource(cat.icon), contentDescription = null, modifier = Modifier.size(18.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                selectedContainerColor = Primary,
                                selectedLabelColor = OnPrimary,
                                selectedLeadingIconColor = OnPrimary,
                            ),
                        )
                    }
                }
            }
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(12.dp),
            horizontalAlignment = Alignment.End,
        ) {
            ExtendedFloatingActionButton(
                onClick = {
                    when {
                        me != null -> mapView.controller.animateTo(me, maxOf(12.0, mapView.zoomLevelDouble), 800L)
                        hasPermission() -> startLocation()
                        else -> permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    }
                },
                icon = { Icon(Icons.Outlined.MyLocation, contentDescription = null) },
                text = { Text(if (locating && me == null) "Finding you…" else "My location") },
                containerColor = Primary,
                contentColor = OnPrimary,
            )
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp),
            ) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                    when (val s = selection) {
                        is Selection.City -> data.cityByName[s.name]?.let {
                            CityPanel(it, me, onSelect, transit = transit, onTransit = onTransit, onOpenGuide = onOpenGuide)
                        } ?: NearestPanel(data, me, onSelect)
                        is Selection.Uni -> {
                            val city = data.universityCity[s.id]?.let { data.cityByName[it] }
                            val uni = city?.universities?.firstOrNull { it.id == s.id }
                            if (uni != null) UniversityPanel(uni, city, me, onSelect, onOpenUniversity) else NearestPanel(data, me, onSelect)
                        }
                        is Selection.Place -> data.places.firstOrNull { it.id == s.id }?.let { PlacePanel(it, data, me, onSelect) } ?: NearestPanel(data, me, onSelect)
                        null -> NearestPanel(data, me, onSelect)
                    }
                }
            }
            Text(
                if (transit) "© memomaps.de ÖPNVKarte (CC BY-SA) · © OpenStreetMap contributors · cities: GeoNames" else "© OpenStreetMap contributors · cities: GeoNames",
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun SearchResults(data: GermanyMap, query: String, onPick: (Selection) -> Unit) {
    val q = query.lowercase()
    val cities = data.cities.filter { it.name.lowercase().contains(q) }.take(5)
    val unis = data.cities.flatMap { c -> c.universities.map { it to c } }
        .filter { (u, c) -> "${u.name} ${c.name}".lowercase().contains(q) }.take(8)
    val places = data.places.filter { "${it.name} ${it.city}".lowercase().contains(q) }.take(5)
    Surface(shape = RoundedCornerShape(12.dp), shadowElevation = 6.dp, modifier = Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(max = 320.dp)) {
        LazyColumn(contentPadding = PaddingValues(8.dp)) {
            if (cities.isEmpty() && unis.isEmpty() && places.isEmpty()) item { Text("Nothing found.", color = InkMuted, modifier = Modifier.padding(12.dp)) }
            items(cities) { c -> ListRow(R.drawable.ic_map_city, c.name, "${plural(c.universities.size)} · ${c.state}") { onPick(Selection.City(c.name)) } }
            items(unis) { (u, c) -> ListRow(R.drawable.ic_map_university, u.name, c.name) { onPick(Selection.Uni(u.id)) } }
            items(places) { p -> ListRow(p.category.icon, p.name, p.city) { onPick(Selection.Place(p.id)) } }
        }
    }
}

@Composable
private fun NearestPanel(data: GermanyMap, me: GeoPoint?, onSelect: (Selection?, Boolean) -> Unit) {
    val uriHandler = LocalUriHandler.current
    if (me == null) {
        Text("Find universities near you", style = MaterialTheme.typography.titleMedium)
        Text(
            "Tap My location and allow location access. Tap any pin to see its details. Your position stays on your phone.",
            style = MaterialTheme.typography.bodyMedium, color = InkMuted,
        )
        return
    }
    val nearest = data.cities.flatMap { c -> c.universities.map { it to c } }
        .map { (u, c) -> Triple(u, c, Geo.distanceKm(me.latitude, me.longitude, c.lat, c.lon)) }
        .sortedBy { it.third }.take(8)
    Text("Nearest universities", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(6.dp))
    nearest.forEach { (u, c, km) -> ListRow(R.drawable.ic_map_university, u.name, c.name, trailing = Geo.formatKm(km)) { onSelect(Selection.Uni(u.id), true) } }
    data.places.filter { it.category == PlaceCategory.AIRPORT }
        .minByOrNull { Geo.distanceKm(me.latitude, me.longitude, it.lat, it.lon) }?.let { a ->
            ListRow(R.drawable.ic_map_airport, "Nearest airport: ${a.name}", Geo.formatKm(Geo.distanceKm(me.latitude, me.longitude, a.lat, a.lon))) { onSelect(Selection.Place(a.id), true) }
        }
    Spacer(Modifier.height(6.dp))
    Text("Near me", style = MaterialTheme.typography.labelLarge)
    ServiceChips(SERVICES.take(3)) { s -> runCatching { uriHandler.openUri(mapsSearch(s.query, me.latitude, me.longitude)) } }
}

@Composable
private fun CityPanel(
    c: MapCity,
    me: GeoPoint?,
    onSelect: (Selection?, Boolean) -> Unit,
    transit: Boolean,
    onTransit: (Boolean) -> Unit,
    onOpenGuide: (String) -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    BackRow { onSelect(null, false) }
    Text(c.state.uppercase(), style = MaterialTheme.typography.labelSmall, color = Primary, fontWeight = FontWeight.Bold)
    Text(c.name, style = MaterialTheme.typography.titleLarge)
    val facts = listOfNotNull(
        c.population.takeIf { it > 0 }?.let { "%,d people".format(java.util.Locale.US, it) },
        me?.let { "${Geo.formatKm(Geo.distanceKm(it.latitude, it.longitude, c.lat, c.lon))} from you" },
    )
    if (facts.isNotEmpty()) Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = InkMuted)
    c.about?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp)) }
    c.rent?.let { rent ->
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CostBox("Room in shared flat", "~€$rent", Modifier.weight(1f))
            CostBox("Monthly budget", "~€${rent + OTHER_MONTHLY_COSTS}", Modifier.weight(1f))
        }
        Text("Rough estimate: rent plus about €$OTHER_MONTHLY_COSTS for food, insurance, phone and transport.", style = MaterialTheme.typography.bodySmall, color = InkMuted)
    }
    Spacer(Modifier.height(8.dp))
    Text(if (c.universities.isEmpty()) "No universities from our list here" else "Universities here (${c.universities.size})", style = MaterialTheme.typography.titleSmall)
    c.universities.forEach { u ->
        val programs = if (u.programs.isNotEmpty()) " · ${u.programs.size} programmes in app" else ""
        ListRow(R.drawable.ic_map_university, u.name, u.type + programs) { onSelect(Selection.Uni(u.id), false) }
    }
    Spacer(Modifier.height(6.dp))
    Text("Getting around", style = MaterialTheme.typography.titleSmall)
    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PillButton(if (transit) "Hide transport lines" else "Show transport lines") { onTransit(!transit) }
        PillButton("Deutschlandticket guide") { onOpenGuide("transport") }
    }
    Spacer(Modifier.height(6.dp))
    Text("Find in ${c.name}", style = MaterialTheme.typography.titleSmall)
    ServiceChips(SERVICES) { s -> runCatching { uriHandler.openUri(mapsSearch("${s.query} ${c.name}", c.lat, c.lon)) } }
}

@Composable
private fun UniversityPanel(
    u: University,
    c: MapCity,
    me: GeoPoint?,
    onSelect: (Selection?, Boolean) -> Unit,
    onOpenUniversity: (String) -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    BackRow { onSelect(null, false) }
    Text(u.type.uppercase(), style = MaterialTheme.typography.labelSmall, color = Primary, fontWeight = FontWeight.Bold)
    Text(u.name, style = MaterialTheme.typography.titleLarge)
    val dist = me?.let { " · ${Geo.formatKm(Geo.distanceKm(it.latitude, it.longitude, c.lat, c.lon))} from you" }.orEmpty()
    Text("${listOfNotNull(c.name, c.state.ifEmpty { null }).joinToString(", ")}$dist", style = MaterialTheme.typography.bodySmall, color = InkMuted)
    Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { runCatching { uriHandler.openUri(transitDirections("${u.name}, ${c.name}, Germany", me)) } }) {
            Icon(Icons.Outlined.DirectionsBus, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("How to get there")
        }
        OutlinedButton(onClick = { onOpenUniversity(u.id) }) { Text("Details & programmes") }
    }
    Text("The pin shows the city centre. How to get there finds the exact campus and the bus, tram or train route from where you are.", style = MaterialTheme.typography.bodySmall, color = InkMuted)
    Spacer(Modifier.height(6.dp))
    ListRow(R.drawable.ic_map_city, "About ${c.name}", listOfNotNull(c.rent?.let { "Rent ~€$it" }, plural(c.universities.size)).joinToString(" · ")) {
        onSelect(Selection.City(c.name), false)
    }
}

@Composable
private fun PlacePanel(p: MapPlace, data: GermanyMap, me: GeoPoint?, onSelect: (Selection?, Boolean) -> Unit) {
    val uriHandler = LocalUriHandler.current
    BackRow { onSelect(null, false) }
    Text(p.category.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Primary, fontWeight = FontWeight.Bold)
    Text(p.name, style = MaterialTheme.typography.titleLarge)
    val dist = me?.let { " · ${Geo.formatKm(Geo.distanceKm(it.latitude, it.longitude, p.lat, p.lon))} from you" }.orEmpty()
    Text((p.address ?: p.city) + dist, style = MaterialTheme.typography.bodySmall, color = InkMuted)
    p.details?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp)) }
    Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { runCatching { uriHandler.openUri(transitDirections(p.address ?: "${p.name}, ${p.city}", me)) } }) {
            Icon(Icons.Outlined.DirectionsBus, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("How to get there")
        }
        p.website?.let { site -> OutlinedButton(onClick = { runCatching { uriHandler.openUri(site) } }) { Text("Website") } }
    }
    if (p.category == PlaceCategory.STATION || p.category == PlaceCategory.AIRPORT) {
        PillButton("Train times & tickets (DB)") { runCatching { uriHandler.openUri(DB_URL) } }
        Spacer(Modifier.height(6.dp))
    }
    data.cityByName[p.city]?.let { c -> ListRow(R.drawable.ic_map_city, "About ${c.name}", "Universities, rent and services") { onSelect(Selection.City(c.name), false) } }
}

@Composable
private fun CitiesTab(data: GermanyMap, budget: Int, me: GeoPoint?, onBudget: (Int) -> Unit, onOpenCity: (String) -> Unit) {
    val cities = data.cities.filter { it.rent != null }.let { list ->
        if (me != null) list.sortedBy { Geo.distanceKm(me.latitude, me.longitude, it.lat, it.lon) } else list.sortedBy { it.rent }
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
    ) {
        item {
            Surface(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, Outline), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("My rent budget", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(if (budget == 0) "Any" else "≤ €$budget", style = MaterialTheme.typography.titleMedium, color = Primary)
                    }
                    Text("For a room in a shared flat (WG). Cities above your budget fade out here and on the map.", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                    Slider(
                        value = budget.toFloat(),
                        onValueChange = { onBudget(((it / 25).toInt() * 25)) },
                        valueRange = 0f..800f,
                        colors = SliderDefaults.colors(thumbColor = Primary, activeTrackColor = Primary),
                    )
                }
            }
        }
        items(cities, key = { it.name }) { c ->
            val fits = budget == 0 || (c.rent ?: 0) <= budget
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Outline),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .alpha(if (fits) 1f else 0.55f)
                    .clickable { onOpenCity(c.name) },
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(c.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), color = if (fits) Color.Unspecified else InkMuted)
                        Surface(shape = CircleShape, color = (if (fits) Good else Danger).copy(alpha = 0.12f)) {
                            Text("~€${c.rent}", color = if (fits) Good else Danger, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp))
                        }
                    }
                    c.about?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = InkMuted, modifier = Modifier.padding(vertical = 4.dp)) }
                    val dist = me?.let { " · ${Geo.formatKm(Geo.distanceKm(it.latitude, it.longitude, c.lat, c.lon))}" }.orEmpty()
                    Text("${plural(c.universities.size)} · ${c.state}$dist", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        item { Text(data.note, style = MaterialTheme.typography.bodySmall, color = InkMuted) }
    }
}

// ---------------------------------------------------------------- small pieces

@Composable
private fun ListRow(@DrawableRes icon: Int, title: String, subtitle: String, trailing: String? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.background)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = Primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (trailing != null) Text(trailing, style = MaterialTheme.typography.labelMedium, color = InkMuted)
        else Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = InkMuted)
    }
}

@Composable
private fun BackRow(onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 4.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = InkMuted, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("All places", style = MaterialTheme.typography.labelMedium, color = InkMuted)
    }
}

@Composable
private fun CostBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.background)
            .padding(10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkMuted)
        Text(value, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun PillButton(text: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = PrimarySoft,
        modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClick),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
    }
}

@Composable
private fun ServiceChips(services: List<Service>, onClick: (Service) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
        items(services) { s ->
            Surface(
                shape = RoundedCornerShape(50),
                color = PrimarySoft,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable { onClick(s) },
            ) {
                Text("${s.label} ↗", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
            }
        }
    }
}

private fun plural(n: Int) = if (n == 1) "1 university" else "$n universities"

// ---------------------------------------------------------------- marker icons

/** A pill with the number of universities, plus the city name when zoomed in. */
private fun cityIcon(context: Context, c: MapCity, fits: Boolean, withLabel: Boolean): BitmapDrawable {
    val dp = context.resources.displayMetrics.density
    val big = c.universities.size >= 5
    val text = "${c.universities.size}"
    val pill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = when {
            !fits -> android.graphics.Color.rgb(148, 163, 184)
            big -> LightPalette.accent.toArgb()
            else -> LightPalette.navy.toArgb()
        }
    }
    val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = (if (big) 13f else 12f) * dp
        typeface = Typeface.DEFAULT_BOLD
    }
    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = LightPalette.navy.toArgb()
        textSize = 12f * dp
        typeface = Typeface.DEFAULT_BOLD
        setShadowLayer(3f * dp, 0f, 0f, android.graphics.Color.WHITE)
    }
    val padX = 8f * dp
    val iconSize = 14f * dp
    val pillW = iconSize + 4f * dp + textPaint.measureText(text) + 2 * padX
    val pillH = textPaint.textSize + 10f * dp
    val labelW = if (withLabel) labelPaint.measureText(c.name) + 8f * dp else 0f
    val w = maxOf(pillW + 4 * dp, labelW)
    val h = pillH + 4 * dp + if (withLabel) labelPaint.textSize + 6f * dp else 0f
    val bmp = Bitmap.createBitmap(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val left = (w - pillW) / 2
    val outer = RectF(left - 2 * dp, 0f, left + pillW + 2 * dp, pillH + 4 * dp)
    canvas.drawRoundRect(outer, outer.height() / 2, outer.height() / 2, border)
    val inner = RectF(left, 2 * dp, left + pillW, pillH + 2 * dp)
    canvas.drawRoundRect(inner, inner.height() / 2, inner.height() / 2, pill)
    canvas.drawIcon(context, R.drawable.ic_map_university, left + padX + iconSize / 2, inner.centerY(), iconSize, android.graphics.Color.WHITE)
    canvas.drawText(text, left + padX + iconSize + 4f * dp, inner.centerY() - (textPaint.descent() + textPaint.ascent()) / 2, textPaint)
    if (withLabel) canvas.drawText(c.name, (w - labelPaint.measureText(c.name)) / 2, h - 4f * dp, labelPaint)
    return BitmapDrawable(context.resources, bmp)
}

/** A white circle with the category's icon and a coloured ring. */
private fun placeIcon(context: Context, category: PlaceCategory): BitmapDrawable {
    val dp = context.resources.displayMetrics.density
    val size = (34 * dp).toInt()
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val r = size / 2f
    val color = when (category) {
        PlaceCategory.OFFICE -> LightPalette.accent
        PlaceCategory.STATION -> LightPalette.info
        else -> LightPalette.primary
    }.toArgb()
    canvas.drawCircle(r, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    canvas.drawCircle(r, r, r - 2.5f * dp, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = android.graphics.Color.WHITE })
    canvas.drawIcon(context, category.icon, r, r, 18f * dp, color)
    return BitmapDrawable(context.resources, bmp)
}

private fun Canvas.drawIcon(context: Context, @DrawableRes icon: Int, x: Float, y: Float, size: Float, color: Int) {
    val drawable = ContextCompat.getDrawable(context, icon)?.mutate() ?: return
    drawable.setTint(color)
    drawable.setBounds((x - size / 2).toInt(), (y - size / 2).toInt(), (x + size / 2).toInt(), (y + size / 2).toInt())
    drawable.draw(this)
}
