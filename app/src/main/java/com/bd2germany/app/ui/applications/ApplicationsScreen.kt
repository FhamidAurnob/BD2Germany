package com.bd2germany.app.ui.applications

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAddCheck
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.data.applications.APPLICATION_STEPS
import com.bd2germany.app.data.applications.AppStatus
import com.bd2germany.app.data.applications.ApplicationRepository
import com.bd2germany.app.data.applications.TrackedApplication
import com.bd2germany.app.ui.components.PrimaryButton
import com.bd2germany.app.ui.components.ScreenScaffold
import com.bd2germany.app.ui.programs.BrandChip
import com.bd2germany.app.ui.programs.Tag
import com.bd2germany.app.ui.programs.UniversityBadge
import com.bd2germany.app.ui.theme.Danger
import com.bd2germany.app.ui.theme.Gold
import com.bd2germany.app.ui.theme.Good
import com.bd2germany.app.ui.theme.Info
import com.bd2germany.app.ui.theme.InkMuted
import com.bd2germany.app.ui.theme.Outline
import com.bd2germany.app.ui.theme.Primary
import com.bd2germany.app.ui.theme.Warn
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun statusColor(s: AppStatus): Color = when (s) {
    AppStatus.Shortlisted -> Primary
    AppStatus.Preparing -> Warn
    AppStatus.Applied -> Info
    AppStatus.Admitted -> Good
    AppStatus.Rejected -> Danger
}

/** The student's own list of favourite universities and programs, with progress for each application. */
@Composable
fun ApplicationsScreen(onBack: () -> Unit, onOpenProgram: (String) -> Unit, onFindPrograms: () -> Unit) {
    val repo = (LocalContext.current.applicationContext as BD2GermanyApplication).applicationRepository
    val apps by repo.applications.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    var showAdd by rememberSaveable { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf<TrackedApplication?>(null) }

    val list = apps.orEmpty()
    ScreenScaffold(
        title = "My applications",
        subtitle = when {
            apps == null -> "Loading…"
            list.isEmpty() -> "Plan and track where you apply"
            else -> "${list.size} on your list · ${list.count { it.status == AppStatus.Applied || it.status == AppStatus.Admitted }} applied · ${list.count { it.status == AppStatus.Admitted }} admitted"
        },
        onBack = onBack,
        actions = {
            IconButton(onClick = { showAdd = true }) { Icon(Icons.Outlined.Add, contentDescription = "Add", tint = Color.White) }
        },
    ) {
        if (apps != null && list.isEmpty()) {
            EmptyApplications(onAdd = { showAdd = true }, onFindPrograms = onFindPrograms)
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
            ) {
                item(key = "summary") { Summary(list) }
                items(list, key = { it.id }) { app ->
                    ApplicationCard(
                        app = app,
                        expanded = expanded == app.id,
                        repo = repo,
                        onToggleExpand = { expanded = if (expanded == app.id) null else app.id },
                        onDelete = { confirmDelete = app },
                        onOpenProgram = onOpenProgram,
                        modifier = Modifier.animateItem(),
                    )
                }
                item(key = "hint") {
                    Text(
                        "Tip: open any programme and tap \"Add to my applications\" to add it here with its deadline.",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkMuted,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }

    if (showAdd) {
        AddApplicationDialog(
            onDismiss = { showAdd = false },
            onAdd = { uni, prog, intake, deadline ->
                scope.launch { repo.add(uni, prog, intake, deadline) }
                showAdd = false
            },
        )
    }
    confirmDelete?.let { app ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Remove from your list?") },
            text = { Text("${app.program.ifBlank { app.university }} and its progress will be removed.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { repo.remove(app.id) }
                    confirmDelete = null
                }) { Text("Remove", color = Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Summary(list: List<TrackedApplication>) {
    val overall = if (list.isEmpty()) 0f else list.map { it.progress }.average().toFloat()
    val animated by animateFloatAsState(overall, tween(700), label = "overall")
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, Outline)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Overall progress", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("${(animated * 100).toInt()}%", style = MaterialTheme.typography.titleMedium, color = Primary)
            }
            Spacer(Modifier.height(10.dp))
            ProgressBar(animated)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AppStatus.entries.forEach { s ->
                    val n = list.count { it.status == s }
                    if (n > 0) Tag("${s.label} $n", statusColor(s))
                }
            }
        }
    }
}

@Composable
private fun ProgressBar(value: Float, color: Color = Primary) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(CircleShape)
            .background(Outline),
    ) {
        Box(
            Modifier
                .fillMaxWidth(value.coerceIn(0f, 1f))
                .height(8.dp)
                .clip(CircleShape)
                .background(color),
        )
    }
}

@Composable
private fun ApplicationCard(
    app: TrackedApplication,
    expanded: Boolean,
    repo: ApplicationRepository,
    onToggleExpand: () -> Unit,
    onDelete: () -> Unit,
    onOpenProgram: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)) }
    val progress by animateFloatAsState(app.progress, tween(500), label = "progress")
    val color = statusColor(app.status)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, Outline),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = appear.value.coerceIn(0f, 1f)
                translationY = (1f - appear.value) * 24.dp.toPx()
            }
            .animateContentSize(),
    ) {
        Column {
            Column(
                Modifier
                    .clickable(onClick = onToggleExpand)
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    UniversityBadge(app.university)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(app.program.ifBlank { app.university }, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (app.program.isNotBlank()) {
                            Text(app.university, style = MaterialTheme.typography.bodyMedium, color = InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    IconButton(onClick = { scope.launch { repo.toggleFavourite(app.id) } }) {
                        Icon(
                            if (app.favourite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = if (app.favourite) "Remove from favourites" else "Mark as favourite",
                            tint = if (app.favourite) Gold else InkMuted,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Tag(app.status.label, color)
                    Tag(app.intake, Primary)
                    if (app.deadline.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Event, contentDescription = null, tint = InkMuted, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(app.deadline, style = MaterialTheme.typography.labelMedium, color = InkMuted)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null, tint = InkMuted)
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { ProgressBar(progress, color) }
                    Spacer(Modifier.width(10.dp))
                    Text("${app.doneSteps.size}/${APPLICATION_STEPS.size}", style = MaterialTheme.typography.labelMedium, color = InkMuted)
                }
            }

            AnimatedVisibility(visible = expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                    Text("Status", style = MaterialTheme.typography.labelLarge, color = InkMuted)
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppStatus.entries.forEach { s ->
                            BrandChip(s.label, app.status == s) { scope.launch { repo.setStatus(app.id, s) } }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Steps", style = MaterialTheme.typography.labelLarge, color = InkMuted)
                    APPLICATION_STEPS.forEachIndexed { i, step ->
                        val done = i in app.doneSteps
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { scope.launch { repo.toggleStep(app.id, i) } }
                                .padding(vertical = 6.dp, horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                if (done) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                contentDescription = null,
                                tint = if (done) Good else InkMuted,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(step, style = MaterialTheme.typography.bodyMedium, color = if (done) InkMuted else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    EditableField("Deadline", app.deadline) { scope.launch { repo.setDeadline(app.id, it) } }
                    Spacer(Modifier.height(8.dp))
                    EditableField("Notes (portal login, contact person, documents…)", app.notes, singleLine = false) {
                        scope.launch { repo.setNotes(app.id, it) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (app.programId != null) {
                            TextButton(onClick = { onOpenProgram(app.programId) }) { Text("Open programme", color = Primary) }
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = onDelete) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = Danger, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Remove", color = Danger)
                        }
                    }
                }
            }
        }
    }
}

/** A text field that saves itself a moment after the student stops typing. */
@Composable
private fun EditableField(label: String, value: String, singleLine: Boolean = true, onSave: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    LaunchedEffect(text) {
        if (text != value) {
            delay(600)
            onSave(text)
        }
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text(label) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        shape = RoundedCornerShape(8.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Primary, focusedLabelColor = Primary, unfocusedBorderColor = Outline, cursorColor = Primary),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun EmptyApplications(onAdd: () -> Unit, onFindPrograms: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(Primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.AutoMirrored.Outlined.PlaylistAddCheck, contentDescription = null, tint = Primary, modifier = Modifier.size(40.dp)) }
        Spacer(Modifier.height(16.dp))
        Text("Your application list is empty", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Add the universities you want to apply to, mark your favourites and tick off each step.",
            style = MaterialTheme.typography.bodyMedium,
            color = InkMuted,
        )
        Spacer(Modifier.height(20.dp))
        PrimaryButton(text = "Add a university", onClick = onAdd)
        TextButton(onClick = onFindPrograms) { Text("Browse programmes first", color = Primary) }
    }
}

@Composable
private fun AddApplicationDialog(onDismiss: () -> Unit, onAdd: (String, String, String, String) -> Unit) {
    var uni by rememberSaveable { mutableStateOf("") }
    var prog by rememberSaveable { mutableStateOf("") }
    var deadline by rememberSaveable { mutableStateOf("") }
    var intake by rememberSaveable { mutableStateOf("Winter") }
    val fieldColors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Primary, focusedLabelColor = Primary, unfocusedBorderColor = Outline, cursorColor = Primary)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to my applications") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(uni, { uni = it }, label = { Text("University") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(prog, { prog = it }, label = { Text("Programme (optional)") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(deadline, { deadline = it }, label = { Text("Deadline, e.g. 15 Jan") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BrandChip("Winter intake", intake == "Winter") { intake = "Winter" }
                    BrandChip("Summer intake", intake == "Summer") { intake = "Summer" }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(uni, prog, intake, deadline) }, enabled = uni.isNotBlank()) { Text("Add", color = if (uni.isNotBlank()) Primary else InkMuted) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
