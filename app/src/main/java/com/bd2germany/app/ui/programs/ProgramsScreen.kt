package com.bd2germany.app.ui.programs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bd2germany.app.data.programs.Degree
import com.bd2germany.app.data.programs.Intake
import com.bd2germany.app.data.programs.Program
import com.bd2germany.app.data.programs.ProgramFacts
import com.bd2germany.app.ui.components.DaadCredit
import com.bd2germany.app.ui.components.DaadLinkCard
import com.bd2germany.app.ui.components.ScreenScaffold
import com.bd2germany.app.ui.theme.BdGreen
import com.bd2germany.app.ui.theme.DeGold
import com.bd2germany.app.ui.theme.InkMuted

@Composable
fun ProgramsScreen(
    onBack: () -> Unit,
    onOpenProgram: (String) -> Unit,
    viewModel: ProgramsViewModel = viewModel(factory = ProgramsViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val f = state.filters

    ScreenScaffold(
        title = "Find programs",
        subtitle = if (state.loading) "Loading…" else "${state.results.size} of ${state.total} programs",
        onBack = onBack,
        actions = {
            IconButton(onClick = viewModel::toggleSavedOnly) {
                Icon(
                    if (f.savedOnly) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = "Show saved only",
                    tint = if (f.savedOnly) DeGold else Color.White,
                )
            }
        },
        headerExtra = {
            TextField(
                value = f.query,
                onValueChange = viewModel::onQuery,
                placeholder = { Text("Search university, city or subject") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = if (f.query.isNotEmpty()) {
                    { IconButton(onClick = { viewModel.onQuery("") }) { Icon(Icons.Outlined.Close, contentDescription = "Clear") } }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                shape = RoundedCornerShape(18.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
            )
        },
    ) {
        FilterRow(state, viewModel)

        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = BdGreen) }
            return@ScreenScaffold
        }

        if (state.results.isEmpty()) {
            DaadLinkCard(Modifier.padding(horizontal = 16.dp))
            EmptyState(onClear = viewModel::clearFilters)
            return@ScreenScaffold
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
        ) {
            item(key = "daad") { DaadLinkCard() }
            items(state.results, key = { it.id }) { program ->
                ProgramCard(
                    program = program,
                    facts = state.details?.factsFor(program),
                    saved = program.id in state.savedIds,
                    onToggleSaved = { viewModel.toggleSaved(program.id) },
                    onClick = { onOpenProgram(program.id) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun FilterRow(state: ProgramsUiState, vm: ProgramsViewModel) {
    val f = state.filters
    Column(Modifier.padding(vertical = 10.dp)) {
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BrandChip("Bachelor", f.degree == Degree.Bachelor) { vm.setDegree(if (f.degree == Degree.Bachelor) null else Degree.Bachelor) }
            BrandChip("Master", f.degree == Degree.Master) { vm.setDegree(if (f.degree == Degree.Master) null else Degree.Master) }
            BrandChip("Winter intake", f.intake == Intake.Winter) { vm.setIntake(if (f.intake == Intake.Winter) null else Intake.Winter) }
            BrandChip("Summer intake", f.intake == Intake.Summer) { vm.setIntake(if (f.intake == Intake.Summer) null else Intake.Summer) }
            BrandChip("No tuition", f.tuitionFreeOnly) { vm.toggleTuitionFree() }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.fields.forEach { field ->
                BrandChip(field, f.field == field) { vm.setField(if (f.field == field) null else field) }
            }
        }
    }
}

@Composable
fun BrandChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shape = RoundedCornerShape(12.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = BdGreen,
            selectedLabelColor = Color.White,
            containerColor = MaterialTheme.colorScheme.surface,
        ),
    )
}

@Composable
private fun ProgramCard(
    program: Program,
    facts: ProgramFacts?,
    saved: Boolean,
    onToggleSaved: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = appear.value.coerceIn(0f, 1f)
                translationY = (1f - appear.value) * 24.dp.toPx()
            }
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                UniversityBadge(program.university)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(program.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(program.university, style = MaterialTheme.typography.bodyMedium, color = InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onToggleSaved) {
                    Icon(
                        if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (saved) "Remove from saved" else "Save",
                        tint = if (saved) DeGold else InkMuted,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = InkMuted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("${program.city}, ${program.state}", style = MaterialTheme.typography.labelMedium, color = InkMuted)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tag(program.degree.name, BdGreen)
                (facts?.intakes ?: program.intakes).forEach { Tag(it.name, Color(0xFF6366F1)) }
                // Most programmes have no checked fee yet, and then nothing is claimed about it.
                if (facts?.tuitionFloor != null) Tag(facts.tuitionText, if (facts.tuitionPerSemester == 0) Color(0xFF0EA5E9) else Color(0xFFF59E0B))
            }
            if (program.fromDaad) DaadCredit()
        }
    }
}

@Composable
fun UniversityBadge(university: String, size: Int = 46) {
    val initials = university.split(" ", "-")
        .filter { it.isNotEmpty() && it.first().isUpperCase() && it !in setOf("University", "Universität", "Technische", "Technical", "Institute", "Hochschule") }
        .take(2)
        .joinToString("") { it.first().toString() }
        .ifEmpty { university.take(2) }
    val palette = listOf(BdGreen, Color(0xFF6366F1), Color(0xFF0EA5E9), Color(0xFFF59E0B), Color(0xFFEC4899), Color(0xFF14B8A6))
    val color = palette[(university.hashCode() and 0x7fffffff) % palette.size]
    Box(
        Modifier
            .size(size.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials, color = color, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun Tag(text: String, color: Color) {
    Text(
        text,
        color = color,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
private fun EmptyState(onClear: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Outlined.SearchOff, contentDescription = null, tint = InkMuted, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(12.dp))
        Text("No programs match", style = MaterialTheme.typography.titleMedium)
        Text("Try fewer filters or a different search.", style = MaterialTheme.typography.bodyMedium, color = InkMuted)
        TextButton(onClick = onClear) { Text("Clear filters", color = BdGreen) }
    }
}
