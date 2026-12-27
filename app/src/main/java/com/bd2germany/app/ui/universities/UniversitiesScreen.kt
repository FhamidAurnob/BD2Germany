package com.bd2germany.app.ui.universities

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.data.universities.University
import com.bd2germany.app.ui.components.DaadCredit
import com.bd2germany.app.ui.components.DaadLinkCard
import com.bd2germany.app.ui.components.PrimaryButton
import com.bd2germany.app.ui.components.ScreenScaffold
import com.bd2germany.app.ui.programs.BrandChip
import com.bd2germany.app.ui.programs.InfoCard
import com.bd2germany.app.ui.programs.KeyValue
import com.bd2germany.app.ui.programs.Tag
import com.bd2germany.app.ui.programs.UniversityBadge
import com.bd2germany.app.ui.theme.InkMuted
import com.bd2germany.app.ui.theme.Outline
import com.bd2germany.app.ui.theme.Primary

@Composable
fun UniversitiesScreen(onBack: () -> Unit, onOpenUniversity: (String) -> Unit) {
    val repo = (LocalContext.current.applicationContext as BD2GermanyApplication).universityRepository
    val all by produceState<List<University>?>(initialValue = null) { value = repo.all() }

    var query by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf<String?>(null) }
    var state by rememberSaveable { mutableStateOf<String?>(null) }
    var withPrograms by rememberSaveable { mutableStateOf(false) }

    val list = all.orEmpty()
    val q = query.trim().lowercase()
    val results = list.filter { u ->
        (q.isEmpty() || u.name.lowercase().contains(q) || (u.city?.lowercase()?.contains(q) == true)) &&
            (type == null || u.type == type) &&
            (state == null || u.state == state) &&
            (!withPrograms || u.programs.isNotEmpty())
    }

    ScreenScaffold(
        title = "Universities",
        subtitle = if (all == null) "Loading…" else "${results.size} of ${list.size} institutions",
        onBack = onBack,
        headerExtra = {
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search by name or city") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = if (query.isNotEmpty()) {
                    { IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, contentDescription = "Clear") } }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
            )
        },
    ) {
        if (all == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Primary) }
            return@ScreenScaffold
        }
        Column(Modifier.padding(vertical = 10.dp)) {
            Row(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BrandChip("Has programmes in app", withPrograms) { withPrograms = !withPrograms }
                list.map { it.type }.distinct().sorted().forEach { t -> BrandChip(t, type == t) { type = if (type == t) null else t } }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                list.mapNotNull { it.state }.distinct().sorted().forEach { s -> BrandChip(s, state == s) { state = if (state == s) null else s } }
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
        ) {
            items(results, key = { it.id }) { u ->
                UniversityRow(u, Modifier.animateItem()) { onOpenUniversity(u.id) }
            }
            item {
                Text(
                    "University list: Hipolabs (MIT License). Cities: GeoNames (CC BY 4.0), matched automatically, so a few may be missing.",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkMuted,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun UniversityRow(u: University, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, Outline),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            UniversityBadge(u.name, size = 44)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(u.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = InkMuted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(u.location, style = MaterialTheme.typography.labelMedium, color = InkMuted)
                }
                if (u.programs.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Tag("${u.programs.size} programme${if (u.programs.size == 1) "" else "s"} in app", Primary)
                }
            }
            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = InkMuted)
        }
    }
}

@Composable
fun UniversityDetailScreen(
    universityId: String,
    onBack: () -> Unit,
    onOpenProgram: (String) -> Unit,
    onShowOnMap: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val repo = (context.applicationContext as BD2GermanyApplication).universityRepository
    val uni by produceState<University?>(initialValue = null, universityId) { value = repo.byId(universityId) }
    val u = uni

    ScreenScaffold(title = u?.name ?: "University", subtitle = u?.location, onBack = onBack) {
        if (u == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Primary) }
            return@ScreenScaffold
        }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
        ) {
            item {
                InfoCard(Icons.Outlined.School, "About") {
                    KeyValue("Type", u.type)
                    KeyValue("City", u.city ?: "Not listed")
                    KeyValue("State", u.state ?: "Not listed")
                    KeyValue("Website", u.domains.firstOrNull() ?: u.website)
                }
            }
            item {
                PrimaryButton(
                    text = "Visit university website",
                    onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u.website))) },
                )
            }
            item {
                OutlinedButton(onClick = { onShowOnMap(u.id) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Map, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Show on the Germany map")
                }
            }
            item {
                Text(
                    if (u.programs.isEmpty()) "Programmes" else "Programmes in this app (${u.programs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            if (u.programs.isEmpty()) {
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Language, contentDescription = null, tint = InkMuted)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "We don't have this university's programmes yet. Check its website, or search for it on DAAD below.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkMuted,
                            )
                        }
                    }
                }
            }
            if (u.programs.isEmpty()) {
                item { DaadLinkCard() }
            }
            if (u.programs.any { it.fromDaad }) {
                item(key = "daad-credit") { DaadCredit() }
            }
            items(u.programs, key = { it.id }) { p ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, Outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenProgram(p.id) },
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Tag(p.degree.name, Primary)
                                p.intakes.forEach { Tag(it.name, Primary) }
                            }
                        }
                        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = InkMuted)
                    }
                }
            }
        }
    }
}
