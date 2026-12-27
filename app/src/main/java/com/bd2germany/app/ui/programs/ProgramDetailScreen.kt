package com.bd2germany.app.ui.programs

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Euro
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Stars
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.data.programs.Program
import com.bd2germany.app.data.programs.ProgramDetails
import com.bd2germany.app.domain.Deadlines
import com.bd2germany.app.ui.components.DaadCredit
import com.bd2germany.app.ui.components.PrimaryButton
import com.bd2germany.app.ui.components.SecondaryButton
import com.bd2germany.app.ui.components.ScreenScaffold
import com.bd2germany.app.ui.finder.StatusTag
import com.bd2germany.app.ui.theme.Gold
import com.bd2germany.app.ui.theme.InkMuted
import com.bd2germany.app.ui.theme.Outline
import com.bd2germany.app.ui.theme.Primary
import com.bd2germany.app.ui.theme.Warn
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
fun ProgramDetailScreen(programId: String, onBack: () -> Unit, onCheckChances: () -> Unit) {
    val context = LocalContext.current
    val repo = (context.applicationContext as BD2GermanyApplication).programRepository
    val program by produceState<Program?>(initialValue = null, programId) { value = repo.byId(programId) }
    val saved by repo.savedIds.collectAsState(initial = emptySet())
    val appRepo = (context.applicationContext as BD2GermanyApplication).applicationRepository
    val tracked by appRepo.applications.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    val details by produceState<ProgramDetails?>(initialValue = null) { value = repo.details() }
    val today = remember { LocalDate.now() }

    val p = program
    val f = p?.let { details?.factsFor(it) }
    ScreenScaffold(
        title = p?.university ?: "Programme",
        subtitle = p?.let { "${it.city}, ${it.state}" },
        onBack = onBack,
        actions = {
            if (p != null) {
                val isSaved = p.id in saved
                IconButton(onClick = { scope.launch { repo.toggleSaved(p.id) } }) {
                    Icon(
                        if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (isSaved) "Remove from saved" else "Save",
                        tint = if (isSaved) Gold else Color.White,
                    )
                }
            }
        },
    ) {
        if (p == null || f == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Primary) }
            return@ScreenScaffold
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UniversityBadge(p.university, size = 56)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(f.currentName ?: p.name, style = MaterialTheme.typography.titleLarge)
                    Text("${p.uniType} · ${p.field}", style = MaterialTheme.typography.bodyMedium, color = InkMuted)
                    Spacer(Modifier.height(6.dp))
                    StatusTag(f)
                    if (p.fromDaad) DaadCredit()
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FactTile(Icons.Outlined.School, "Degree", p.degree.name, Modifier.weight(1f))
                FactTile(Icons.Outlined.AccessTime, "Duration", if (p.durationSemesters > 0) "${p.durationSemesters} semesters" else "Not known", Modifier.weight(1f))
                FactTile(Icons.Outlined.Stars, "Credits", if (p.ects > 0) "${p.ects} ECTS" else "Not known", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FactTile(Icons.Outlined.Language, "Taught in", p.language, Modifier.weight(1f))
                FactTile(Icons.Outlined.RecordVoiceOver, "IELTS", f.ieltsMin?.let { "$it+" } ?: "Not known", Modifier.weight(1f))
                FactTile(Icons.Outlined.Euro, "Tuition", when { f.tuitionPerSemester == 0 -> "None"; f.tuitionPerSemester != null -> "€${f.tuitionPerSemester}"; f.tuitionMin != null -> "€${f.tuitionMin}+"; else -> "Not known" }, Modifier.weight(1f))
            }

            InfoCard(Icons.Outlined.Event, "Intakes and deadlines") {
                f.intakes.forEach { semester ->
                    val dates = f.deadlines.filter { it.semester == semester }.map { Deadlines.next(it, today) }.sortedBy { it.closes }
                    if (dates.isEmpty()) KeyValue("${semester.name} semester", "Not known")
                    dates.forEach { d ->
                        KeyValue("${d.deadline.label ?: "Closes"}, for ${d.intake}", Deadlines.format(d.closes))
                        val how = if (!f.isSourced) "Unchecked estimate" else if (d.confirmed) "Named for this intake" else "Expected from the yearly date"
                        Text(d.opens?.let { "Opens ${Deadlines.format(it)}. $how" } ?: how, style = MaterialTheme.typography.labelMedium, color = InkMuted)
                    }
                }
                KeyValue("Apply through", f.viaText)
            }

            InfoCard(Icons.Outlined.Euro, "Costs") {
                KeyValue("Tuition", f.tuitionText)
                KeyValue("Semester contribution", f.semesterContribution?.let { "About €$it" } ?: "Not known")
                f.applicationFee?.let { KeyValue("Application fee", if (it == 0) "None" else "€$it") }
                f.tuitionNote?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = InkMuted) }
                KeyValue("Living costs (blocked account)", "≈ €992 / month")
            }

            InfoCard(Icons.Outlined.School, "Admission requirements") {
                Text(f.background ?: "Not known. See the official page.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                f.minGermanGrade?.let { KeyValue("Minimum grade (German scale)", "$it") }
                f.toeflMin?.let { KeyValue("TOEFL iBT", "${it.toInt()}+") }
                f.englishLevel?.let { KeyValue("English level", it) }
                f.ectsRequired.forEach { KeyValue(it.area, "${it.ects.toInt()} ECTS") }
                p.germanLevel?.let { KeyValue("German level", it) }
                f.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = InkMuted) }
            }

            Surface(shape = RoundedCornerShape(12.dp), color = Warn.copy(alpha = 0.12f)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = Warn)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Deadlines, fees and requirements change every year. Always confirm on the official university page before applying.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            val onList = tracked.any { it.programId == p.id }
            PrimaryButton(
                text = if (onList) "✓ On my applications list" else "Add to my applications",
                onClick = {
                    if (onList) {
                        Toast.makeText(context, "Already on your list. Open My applications to track it.", Toast.LENGTH_SHORT).show()
                    } else {
                        scope.launch { appRepo.addProgram(p, f) }
                        Toast.makeText(context, "Added to My applications", Toast.LENGTH_SHORT).show()
                    }
                },
            )
            SecondaryButton(
                text = if (p.fromDaad) "Open programme page on DAAD" else "Open official website",
                onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(f.source ?: p.website))) },
            )
            SecondaryButton(
                text = "Check my admission chances",
                onClick = onCheckChances,
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun FactTile(icon: ImageVector, label: String, value: String, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, Outline), modifier = modifier) {
        Column(Modifier.padding(12.dp)) {
            Icon(icon, contentDescription = null, tint = Primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = InkMuted)
            Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
    }
}

@Composable
fun InfoCard(icon: ImageVector, title: String, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, Outline), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(icon, contentDescription = null, tint = Primary, modifier = Modifier.size(18.dp)) }
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
fun KeyValue(key: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(key, style = MaterialTheme.typography.bodyMedium, color = InkMuted, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(value, style = MaterialTheme.typography.labelLarge)
    }
}
