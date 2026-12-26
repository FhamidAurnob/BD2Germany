package com.bd2germany.app.ui.chances

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.data.programs.Degree
import com.bd2germany.app.data.programs.Program
import com.bd2germany.app.data.programs.ProgramDetails
import com.bd2germany.app.domain.ChanceEstimator
import com.bd2germany.app.domain.ChanceEstimator.Level
import com.bd2germany.app.ui.components.ScreenScaffold
import com.bd2germany.app.ui.programs.BrandChip
import com.bd2germany.app.ui.programs.InfoCard
import com.bd2germany.app.ui.programs.UniversityBadge
import com.bd2germany.app.ui.theme.BdGreen
import com.bd2germany.app.ui.theme.DeGold
import com.bd2germany.app.ui.theme.DeRed
import com.bd2germany.app.ui.theme.InkMuted
import com.bd2germany.app.ui.theme.Outline

private fun levelColor(level: Level): Color = when (level) {
    Level.Strong -> BdGreen
    Level.GoodMatch -> Color(0xFF0EA5E9)
    Level.Ambitious -> Color(0xFFF59E0B)
    Level.Unlikely -> DeRed
    Level.NotEligible -> InkMuted
}

@Composable
fun ChancesScreen(onBack: () -> Unit, onOpenProgram: (String) -> Unit, highlightProgramId: String? = null) {
    val repo = (LocalContext.current.applicationContext as BD2GermanyApplication).programRepository
    val programs by produceState(initialValue = emptyList<Program>()) { value = repo.all() }

    val details by produceState<ProgramDetails?>(initialValue = null) { value = repo.details() }

    var grade by rememberSaveable { mutableStateOf("2.5") }
    var ielts by rememberSaveable { mutableStateOf("6.5") }
    var ects by rememberSaveable { mutableFloatStateOf(80f) }
    var work by rememberSaveable { mutableIntStateOf(0) }
    var gre by rememberSaveable { mutableStateOf(false) }
    var pub by rememberSaveable { mutableStateOf(false) }
    var field by rememberSaveable { mutableStateOf<String?>(null) }

    val g = grade.toDoubleOrNull()?.takeIf { it in 1.0..4.0 }
    val profile = g?.let {
        ChanceEstimator.Profile(it, ielts.toDoubleOrNull(), ects.toInt(), work, gre, pub)
    }
    val masters = programs.filter { it.degree == Degree.Master }
    val results = if (profile == null) emptyList() else masters
        .filter { field == null || it.field == field }
        .map { it to ChanceEstimator.estimate(profile, it.competitiveGrade, details?.factsFor(it)?.ieltsMin ?: it.ieltsMin, it.germanLevel) }
        .sortedWith(compareByDescending<Pair<Program, ChanceEstimator.Estimate>> { it.first.id == highlightProgramId }.thenByDescending { it.second.score })

    ScreenScaffold(title = "Admission chances", subtitle = "A rough guide for master's programs", onBack = onBack) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
        ) {
            item {
                InfoCard(Icons.Outlined.Person, "Your profile") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NumberInput("German grade (1.0–4.0)", grade, Modifier.weight(1f)) { grade = it }
                        NumberInput("IELTS", ielts, Modifier.weight(0.6f)) { ielts = it }
                    }
                    Text("Don't know your German grade? Use the VPD calculator first.", style = MaterialTheme.typography.labelMedium, color = InkMuted, modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(12.dp))
                    LabeledSlider("Subject match (from ECTS matcher)", "${ects.toInt()}%", ects, 0f..100f, 19) { ects = it }
                    LabeledSlider("Work experience", if (work == 0) "None" else "$work yr", work.toFloat(), 0f..5f, 4) { work = it.toInt() }
                    ToggleRow("GRE score", gre) { gre = it }
                    ToggleRow("Research paper / publication", pub) { pub = it }
                }
            }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BrandChip("All fields", field == null) { field = null }
                    masters.map { it.field }.distinct().sorted().forEach { f -> BrandChip(f, field == f) { field = f } }
                }
            }
            if (profile == null) {
                item { Text("Enter a German grade between 1.0 and 4.0 to see estimates.", color = InkMuted, style = MaterialTheme.typography.bodyMedium) }
            }
            items(results, key = { it.first.id }) { (program, estimate) ->
                ResultCard(program, estimate, highlighted = program.id == highlightProgramId) { onOpenProgram(program.id) }
            }
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = DeGold.copy(alpha = 0.14f)) {
                    Row(Modifier.padding(12.dp)) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = Color(0xFFB7791F))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "This is an estimate from simple rules, not a promise. Universities also judge your statement of purpose, recommendation letters and how well your courses match. Bachelor's admission depends on Studienkolleg or prior university study, so it isn't scored here.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultCard(program: Program, estimate: ChanceEstimator.Estimate, highlighted: Boolean, onClick: () -> Unit) {
    val color = levelColor(estimate.level)
    val bar by animateFloatAsState(estimate.score.toFloat(), tween(600), label = "chance-bar")
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (highlighted) 4.dp else 1.dp,
        border = if (highlighted) androidx.compose.foundation.BorderStroke(2.dp, DeGold) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UniversityBadge(program.university, size = 40)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(program.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(program.university, style = MaterialTheme.typography.labelMedium, color = InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    estimate.level.label,
                    color = color,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(color.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Outline),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(bar)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(color),
                )
            }
            estimate.reasons.firstOrNull()?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.labelMedium, color = InkMuted)
            }
        }
    }
}

@Composable
private fun NumberInput(label: String, value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> if (v.length <= 4 && v.all { it.isDigit() || it == '.' }) onChange(v) },
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BdGreen, focusedLabelColor = BdGreen, unfocusedBorderColor = Outline, cursorColor = BdGreen),
        modifier = modifier,
    )
}

@Composable
private fun LabeledSlider(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int, onChange: (Float) -> Unit) {
    Column {
        Row {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = BdGreen)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(thumbColor = BdGreen, activeTrackColor = BdGreen, inactiveTrackColor = Outline),
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = BdGreen))
    }
}
