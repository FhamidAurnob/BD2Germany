package com.bd2germany.app.ui.ects

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Rule
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bd2germany.app.domain.EctsCalculator
import com.bd2germany.app.ui.components.ScreenScaffold
import com.bd2germany.app.ui.programs.BrandChip
import com.bd2germany.app.ui.programs.InfoCard
import com.bd2germany.app.ui.theme.BdGreen
import com.bd2germany.app.ui.theme.DeGold
import com.bd2germany.app.ui.theme.DeRed
import com.bd2germany.app.ui.theme.InkMuted
import com.bd2germany.app.ui.theme.Outline

private fun fmt(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else String.format(java.util.Locale.US, "%.1f", v)

@Composable
fun EctsScreen(onBack: () -> Unit, vm: EctsViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val factor = s.factor

    ScreenScaffold(title = "ECTS matcher", subtitle = "Compare your courses with a program's requirements", onBack = onBack) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            MatchSummary(s.overallPercent, hasRequirements = s.categories.isNotEmpty())

            InfoCard(Icons.Outlined.SwapHoriz, "1. Convert your credits") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SmallNumberField("Total credits of degree", s.totalCredits, Modifier.weight(1f), vm::setTotalCredits)
                    SmallNumberField("Years", s.years, Modifier.weight(0.6f), vm::setYears)
                }
                Spacer(Modifier.height(10.dp))
                Surface(shape = RoundedCornerShape(14.dp), color = BdGreen.copy(alpha = 0.10f), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (factor != null) "1 credit = ${String.format(java.util.Locale.US, "%.2f", factor)} ECTS  ·  whole degree ≈ ${fmt((s.years.toDoubleOrNull() ?: 0.0) * 60)} ECTS"
                        else "Enter your degree's total credits and length",
                        style = MaterialTheme.typography.labelLarge,
                        color = BdGreen,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            InfoCard(Icons.Outlined.Rule, "2. Program requirements") {
                Text("Start from a typical template, then edit to match the program's official list.", style = MaterialTheme.typography.bodyMedium, color = InkMuted)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ectsTemplates.forEach { t -> BrandChip(t.name, false) { vm.applyTemplate(t) } }
                }
                Spacer(Modifier.height(12.dp))
                s.matches.forEach { m -> CategoryRow(m, onRemove = { vm.removeCategory(m.category.id) }) }
                AddCategoryRow(onAdd = vm::addCategory)
            }

            InfoCard(Icons.Outlined.ViewList, "3. Your courses") {
                if (s.courses.isEmpty()) {
                    Text("Add the courses from your transcript that fit each requirement.", style = MaterialTheme.typography.bodyMedium, color = InkMuted)
                    Spacer(Modifier.height(8.dp))
                }
                s.courses.forEach { c ->
                    val cat = s.categories.firstOrNull { it.id == c.categoryId }
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${fmt(c.credits)} credits → ${factor?.let { fmt(c.credits * it) } ?: "?"} ECTS · ${cat?.name ?: "No category"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = InkMuted,
                            )
                        }
                        IconButton(onClick = { vm.removeCourse(c.id) }) { Icon(Icons.Outlined.Close, contentDescription = "Remove course", tint = InkMuted) }
                    }
                }
                AddCourseForm(categories = s.categories, onAdd = vm::addCourse)
            }
        }
    }
}

@Composable
private fun MatchSummary(percent: Int, hasRequirements: Boolean) {
    val animated by animateFloatAsState(percent / 100f, tween(700), label = "match")
    val color by animateColorAsState(
        when {
            percent >= 90 -> BdGreen
            percent >= 60 -> DeGold
            else -> DeRed
        },
        label = "match-color",
    )
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val w = 10.dp.toPx()
                    drawCircle(Outline, style = Stroke(w), radius = size.minDimension / 2 - w / 2)
                    drawArc(color, -90f, 360f * animated, false, style = Stroke(w, cap = StrokeCap.Round),
                        topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2),
                        size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w))
                }
                Text("$percent%", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = color)
            }
            Spacer(Modifier.width(18.dp))
            Column {
                Text("Requirement match", style = MaterialTheme.typography.titleMedium)
                Text(
                    when {
                        !hasRequirements -> "Pick a template or add requirements below."
                        percent >= 90 -> "Great fit. You cover almost every required area."
                        percent >= 60 -> "Partial fit. Some areas are short of ECTS."
                        else -> "Weak fit. You may be missing key subjects."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted,
                )
            }
        }
    }
}

@Composable
private fun CategoryRow(m: EctsCalculator.CategoryMatch, onRemove: () -> Unit) {
    val progress by animateFloatAsState(m.progress, tween(600), label = "cat-progress")
    val color = if (m.isMet) BdGreen else if (m.progress >= 0.5f) DeGold else DeRed
    Column(Modifier.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (m.isMet) Icon(Icons.Outlined.CheckCircle, contentDescription = "Met", tint = BdGreen, modifier = Modifier.size(18.dp).padding(end = 2.dp))
            Text(m.category.name, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text("${fmt(m.matchedEcts)} / ${fmt(m.category.requiredEcts)} ECTS", style = MaterialTheme.typography.labelMedium, color = color)
            IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = "Remove requirement", tint = InkMuted, modifier = Modifier.size(16.dp))
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(Outline),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(progress)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
private fun AddCategoryRow(onAdd: (String, Double) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var ects by rememberSaveable { mutableStateOf("") }
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SmallTextField("Requirement", name, Modifier.weight(1f)) { name = it }
        SmallNumberField("ECTS", ects, Modifier.weight(0.5f)) { ects = it }
        AddButton(enabled = name.isNotBlank() && (ects.toDoubleOrNull() ?: 0.0) > 0) {
            onAdd(name, ects.toDouble()); name = ""; ects = ""
        }
    }
}

@Composable
private fun AddCourseForm(categories: List<EctsCalculator.Category>, onAdd: (String, Double, Long?) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var credits by rememberSaveable { mutableStateOf("") }
    var categoryId by remember { mutableStateOf<Long?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    val selected = categories.firstOrNull { it.id == categoryId }

    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SmallTextField("Course name", name, Modifier.weight(1f)) { name = it }
        SmallNumberField("Credits", credits, Modifier.weight(0.5f)) { credits = it }
    }
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) {
            OutlinedButton(onClick = { menuOpen = true }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Text(selected?.name ?: "Choose requirement", color = if (selected == null) InkMuted else MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f), maxLines = 1)
                Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, tint = InkMuted)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                if (categories.isEmpty()) {
                    DropdownMenuItem(text = { Text("Add a requirement first") }, onClick = { menuOpen = false })
                }
                categories.forEach { c ->
                    DropdownMenuItem(text = { Text(c.name) }, onClick = { categoryId = c.id; menuOpen = false })
                }
            }
        }
        AddButton(enabled = name.isNotBlank() && (credits.toDoubleOrNull() ?: 0.0) > 0) {
            onAdd(name, credits.toDouble(), categoryId); name = ""; credits = ""
        }
    }
}

@Composable
private fun AddButton(enabled: Boolean, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = BdGreen, contentColor = Color.White),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.size(52.dp),
    ) { Icon(Icons.Outlined.Add, contentDescription = "Add") }
}

@Composable
private fun SmallTextField(label: String, value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BdGreen, focusedLabelColor = BdGreen, unfocusedBorderColor = Outline, cursorColor = BdGreen),
        modifier = modifier,
    )
}

@Composable
private fun SmallNumberField(label: String, value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> if (v.length <= 6 && v.all { it.isDigit() || it == '.' }) onChange(v) },
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BdGreen, focusedLabelColor = BdGreen, unfocusedBorderColor = Outline, cursorColor = BdGreen),
        modifier = modifier,
    )
}
