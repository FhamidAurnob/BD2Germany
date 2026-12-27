package com.bd2germany.app.ui.vpd

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.domain.GradeConverter
import com.bd2germany.app.ui.components.ScreenScaffold
import com.bd2germany.app.ui.programs.BrandChip
import com.bd2germany.app.ui.programs.InfoCard
import com.bd2germany.app.ui.theme.Danger
import com.bd2germany.app.ui.theme.Good
import com.bd2germany.app.ui.theme.Info
import com.bd2germany.app.ui.theme.InkMuted
import com.bd2germany.app.ui.theme.Outline
import com.bd2germany.app.ui.theme.Primary
import com.bd2germany.app.ui.theme.Warn

private data class ScalePreset(val label: String, val max: String, val min: String)

private val presets = listOf(
    ScalePreset("CGPA out of 4.00", "4.00", "2.00"),
    ScalePreset("GPA out of 5.00 (SSC/HSC)", "5.00", "1.00"),
    ScalePreset("Percentage", "100", "40"),
)

@Composable
fun VpdScreen(onBack: () -> Unit) {
    var grade by rememberSaveable { mutableStateOf("") }
    var max by rememberSaveable { mutableStateOf("4.00") }
    var min by rememberSaveable { mutableStateOf("2.00") }

    val result = GradeConverter.convert(grade.toDoubleOrNull(), max.toDoubleOrNull(), min.toDoubleOrNull())
    val profile = (LocalContext.current.applicationContext as BD2GermanyApplication).profileRepository
    // Remembered for the admission chances and the website's dashboard.
    LaunchedEffect(result) { if (result is GradeConverter.Result.Ok) profile.saveGermanGrade(result.truncated) }

    ScreenScaffold(title = "VPD grade calculator", subtitle = "Convert your grade to the German scale", onBack = onBack) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GradeGauge(result)

            InfoCard(Icons.Outlined.Calculate, "Your grades") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                    presets.take(2).forEach { p ->
                        BrandChip(p.label.substringBefore(" ("), max == p.max && min == p.min) { max = p.max; min = p.min }
                    }
                }
                BrandChip(presets[2].label, max == presets[2].max && min == presets[2].min) { max = presets[2].max; min = presets[2].min }
                Spacer(Modifier.height(12.dp))
                NumberField("Your CGPA / grade", grade) { grade = it }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NumberField("Best possible", max, Modifier.weight(1f)) { max = it }
                    NumberField("Lowest pass", min, Modifier.weight(1f)) { min = it }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Check your transcript for the lowest passing grade. Many Bangladeshi universities use 2.00 on a 4.00 scale, but some differ.",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkMuted,
                )
            }

            InfoCard(Icons.Outlined.Functions, "How it's calculated") {
                Text("Modified Bavarian formula", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    "German grade = 1 + 3 × (Best − Yours) ÷ (Best − Lowest pass)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Primary,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "1.0 is the best German grade and 4.0 the lowest pass. A VPD (Vorprüfungsdokumentation) is the official version of this conversion, issued by uni-assist for universities that ask for it. Your official result may differ slightly.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted,
                )
            }
        }
    }
}

@Composable
private fun NumberField(label: String, value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> if (v.length <= 6 && v.all { it.isDigit() || it == '.' }) onChange(v) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Primary, focusedLabelColor = Primary, unfocusedBorderColor = Outline, cursorColor = Primary),
        modifier = modifier.fillMaxWidth(),
    )
}

private fun bandColor(band: GradeConverter.Band): Color = when (band) {
    GradeConverter.Band.VeryGood -> Good
    GradeConverter.Band.Good -> Info
    GradeConverter.Band.Satisfactory -> Warn
    GradeConverter.Band.Sufficient -> Danger
}

/** Semicircle gauge: needle sweeps from 4.0 (left) to 1.0 (right). */
@Composable
private fun GradeGauge(result: GradeConverter.Result) {
    val ok = result as? GradeConverter.Result.Ok
    val fraction = ok?.let { ((4.0 - it.truncated) / 3.0).toFloat() } ?: 0f
    val animated by animateFloatAsState(fraction, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow), label = "gauge")
    val color by animateColorAsState(ok?.let { bandColor(it.band) } ?: InkMuted, label = "gauge-color")

    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, Outline), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(width = 240.dp, height = 130.dp), contentAlignment = Alignment.BottomCenter) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 18.dp.toPx()
                    val d = size.width - stroke
                    val topLeft = Offset(stroke / 2, stroke / 2)
                    val arc = Size(d, d)
                    drawArc(Outline, 180f, 180f, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(
                        brush = Brush.sweepGradient(
                            0f to Good, 0.5f to Danger, 0.68f to Warn, 0.84f to Info, 1f to Good,
                            center = Offset(size.width / 2, stroke / 2 + d / 2),
                        ),
                        startAngle = 180f,
                        sweepAngle = 180f * animated,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arc,
                        style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                }
                AnimatedContent(
                    targetState = ok?.truncated,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "grade",
                ) { g ->
                    Text(
                        text = g?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "–",
                        fontSize = 44.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = color,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            when (result) {
                is GradeConverter.Result.Ok -> {
                    Text("${result.band.english} · ${result.band.german}", style = MaterialTheme.typography.titleMedium, color = color)
                    Text(
                        "Exact: ${String.format(java.util.Locale.US, "%.2f", result.exact)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkMuted,
                    )
                }
                is GradeConverter.Result.Invalid -> Text(result.reason, style = MaterialTheme.typography.bodyMedium, color = InkMuted)
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("4.0 pass", style = MaterialTheme.typography.labelMedium, color = InkMuted)
                Text("1.0 best", style = MaterialTheme.typography.labelMedium, color = InkMuted)
            }
        }
    }
}
