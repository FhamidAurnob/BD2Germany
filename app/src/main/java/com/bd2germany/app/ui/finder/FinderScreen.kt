package com.bd2germany.app.ui.finder

import android.content.Intent as AndroidIntent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.data.programs.Degree
import com.bd2germany.app.data.programs.FactStatus
import com.bd2germany.app.data.programs.Intake
import com.bd2germany.app.data.programs.Program
import com.bd2germany.app.data.programs.ProgramDetails
import com.bd2germany.app.data.programs.ProgramFacts
import com.bd2germany.app.domain.Deadlines
import com.bd2germany.app.domain.GradeConverter
import com.bd2germany.app.domain.ProgramMatcher
import com.bd2germany.app.domain.ProgramMatcher.State
import com.bd2germany.app.domain.ProgramMatcher.Verdict
import com.bd2germany.app.ui.components.DaadCredit
import com.bd2germany.app.ui.components.DecimalField
import com.bd2germany.app.ui.components.Picker
import com.bd2germany.app.ui.components.ScreenScaffold
import com.bd2germany.app.ui.components.SwitchRow
import com.bd2germany.app.ui.components.toDecimal
import com.bd2germany.app.ui.programs.InfoCard
import com.bd2germany.app.ui.programs.KeyValue
import com.bd2germany.app.ui.programs.Tag
import com.bd2germany.app.ui.theme.Danger
import com.bd2germany.app.ui.theme.Good
import com.bd2germany.app.ui.theme.InkMuted
import com.bd2germany.app.ui.theme.Outline
import com.bd2germany.app.ui.theme.Primary
import com.bd2germany.app.ui.theme.Warn
import java.time.LocalDate

private enum class Scale(val label: String, val max: Double, val min: Double) {
    Cgpa4("CGPA out of 4.00", 4.0, 2.0),
    Cgpa5("GPA out of 5.00", 5.0, 2.0),
    Percent("Percentage", 100.0, 40.0),
    German("German grade (1.0 to 4.0)", 0.0, 0.0),
}


/** Where the facts come from, in the same words on every screen. */
@Composable
fun StatusTag(f: ProgramFacts) = when (f.status) {
    FactStatus.Verified -> Tag("Checked ${f.lastChecked?.let { Deadlines.format(LocalDate.parse(it)) }.orEmpty()}", Good)
    FactStatus.Daad -> Tag("From DAAD ${f.lastChecked?.let { Deadlines.format(LocalDate.parse(it)) }.orEmpty()}", Good)
    FactStatus.Estimate -> Tag("Unchecked estimate", Warn)
    FactStatus.Listing -> Tag("Details not known yet", InkMuted)
}

/** Students enter their background and see which programmes' stated requirements they meet. */
@Composable
fun FinderScreen(onBack: () -> Unit, onOpenProgram: (String) -> Unit) {
    val context = LocalContext.current
    val repo = (context.applicationContext as BD2GermanyApplication).programRepository
    val loaded by produceState<Pair<List<Program>, ProgramDetails>?>(initialValue = null) { value = repo.all() to repo.details() }
    val today = remember { LocalDate.now() }

    var degree by rememberSaveable { mutableStateOf(Degree.Master) }
    var subject by rememberSaveable { mutableStateOf<String?>(null) }
    var scale by rememberSaveable { mutableStateOf(Scale.Cgpa4) }
    var result by rememberSaveable { mutableStateOf("") }
    var pass by rememberSaveable { mutableStateOf("") }
    var test by rememberSaveable { mutableStateOf(ProgramMatcher.Test.Ielts) }
    var score by rememberSaveable { mutableStateOf("") }
    var total by rememberSaveable { mutableStateOf("160") }
    // One entry per ProgramMatcher.AREAS, in the same order.
    var areas by rememberSaveable { mutableStateOf(ArrayList(ProgramMatcher.AREAS.map { "" })) }
    var showAreas by rememberSaveable { mutableStateOf(false) }
    var intake by rememberSaveable { mutableStateOf<Intake?>(null) }
    var privateOnly by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var maxTuition by rememberSaveable { mutableStateOf<Int?>(null) }
    var withDetails by rememberSaveable { mutableStateOf(false) }

    val own = result.toDecimal()
    val converted = if (own == null || scale == Scale.German) null else GradeConverter.convert(own, scale.max, pass.toDecimal() ?: scale.min)
    val germanGrade = when {
        scale == Scale.German -> own?.takeIf { it in 1.0..4.0 }
        else -> (converted as? GradeConverter.Result.Ok)?.truncated
    }
    val gradeNote = when {
        own == null -> "Add your result to compare it with minimum grades."
        scale == Scale.German -> if (germanGrade == null) "A German grade is between 1.0 and 4.0." else ""
        converted is GradeConverter.Result.Invalid -> converted.reason
        else -> "Your result is about $germanGrade on the German scale, where 1.0 is best."
    }

    val all = remember(loaded, degree, subject, germanGrade, test, score, total, areas, intake, privateOnly, maxTuition) {
        val (programs, details) = loaded ?: return@remember emptyList()
        val credits = ProgramMatcher.AREAS.mapIndexedNotNull { i, (id, _) -> areas[i].toDecimal()?.let { id to it } }.toMap()
        ProgramMatcher.find(
            programs, details::factsFor,
            ProgramMatcher.Student(germanGrade, test, score.toDecimal(), total.toDecimal(), credits),
            ProgramMatcher.Filters(degree, details.subjects.firstOrNull { it.id == subject }?.match, intake, privateOnly, maxTuition),
        )
    }
    val checked = all.filter { it.facts.isSourced }
    val results = if (withDetails) checked else all

    ScreenScaffold(title = "Programme finder", subtitle = "Which programmes fit your background?", onBack = onBack) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        ) {
            item(key = "background") {
                InfoCard(Icons.Outlined.Person, "Your background") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Pair2(
                            { Picker("I want to study a", degree, listOf(Degree.Master to "Master's", Degree.Bachelor to "Bachelor's"), { degree = it }, it) },
                            { Picker("Subject area", subject, listOf<Pair<String?, String>>(null to "All subjects") + loaded?.second?.subjects.orEmpty().map { s -> s.id to s.label }, { subject = it }, it) },
                        )
                        Pair2(
                            { Picker("Grading system", scale, Scale.entries.map { s -> s to s.label }, { scale = it; pass = "" }, it) },
                            { DecimalField("Your result", result, { result = it }, it, "e.g. 3.45") },
                        )
                        Pair2(
                            { m -> if (scale != Scale.German) DecimalField("Lowest passing grade", pass, { pass = it }, m, scale.min.toString()) else Spacer(m) },
                            { DecimalField("Total bachelor's credits", total, { total = it }, it) },
                        )
                        if (gradeNote.isNotEmpty()) Text(gradeNote, style = MaterialTheme.typography.labelMedium, color = InkMuted)
                        Pair2(
                            { Picker("English test", test, ProgramMatcher.Test.entries.map { t -> t to t.label }, { test = it }, it) },
                            { m -> if (test != ProgramMatcher.Test.None) DecimalField("Score", score, { score = it }, m, if (test == ProgramMatcher.Test.Ielts) "e.g. 6.5" else "e.g. 90") else Spacer(m) },
                        )
                        TextButton(onClick = { showAreas = !showAreas }) {
                            Text(if (showAreas) "Hide credits by subject" else "Add credits by subject to check ECTS", color = Primary)
                        }
                        if (showAreas) {
                            Text(
                                "Enter the credits from your transcript. Germany counts your whole bachelor's as 180 ECTS, so they are converted for you.",
                                style = MaterialTheme.typography.labelMedium, color = InkMuted,
                            )
                            ProgramMatcher.AREAS.forEachIndexed { i, (_, label) ->
                                DecimalField(label, areas[i], { v -> areas = ArrayList(areas).also { it[i] = v } }, placeholder = "credits")
                            }
                        }
                    }
                }
            }
            item(key = "filters") {
                InfoCard(Icons.Outlined.FilterList, "Filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Pair2(
                            { Picker("Semester", intake, listOf(null to "Winter or summer", Intake.Winter to "Winter", Intake.Summer to "Summer"), { intake = it }, it) },
                            { Picker("University", privateOnly, listOf(null to "Public or private", false to "Public", true to "Private"), { privateOnly = it }, it) },
                        )
                        Picker("Tuition per semester", maxTuition, listOf(null to "Any amount", 0 to "No tuition", 500 to "Up to €500", 1500 to "Up to €1,500", 5000 to "Up to €5,000"), { maxTuition = it })
                        SwitchRow("Only programmes with details", withDetails) { withDetails = it }
                    }
                }
            }
            item(key = "summary") {
                Text(
                    if (loaded == null) "Loading…"
                    else "${checked.count { it.verdict == Verdict.Fits }} meet what we could compare, ${checked.count { it.verdict == Verdict.Gap }} have something missing, " +
                        "${checked.count { it.verdict == Verdict.Unknown }} you need to check. ${all.size - checked.size} more have no details yet.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (loaded != null && results.isEmpty()) {
                item(key = "empty") {
                    Text(
                        if (withDetails) "No programme with details matches. Turn off \"Only programmes with details\" to see the rest of the list." else "No programme matches. Try another subject or remove a filter.",
                        style = MaterialTheme.typography.bodyMedium, color = InkMuted,
                    )
                }
            }
            items(results, key = { it.program.id }) { m ->
                MatchCard(m, today, intake, onOpen = { onOpenProgram(m.program.id) }, onSource = { url -> runCatching { context.startActivity(AndroidIntent(AndroidIntent.ACTION_VIEW, Uri.parse(url))) } })
            }
            item(key = "note") {
                Text("A match is not an offer. ${loaded?.second?.note.orEmpty()}", style = MaterialTheme.typography.labelMedium, color = InkMuted)
            }
        }
    }
}

/** Two fields side by side, sharing the width. */
@Composable
private fun Pair2(first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        first(Modifier.weight(1f))
        second(Modifier.weight(1f))
    }
}

@Composable
private fun MatchCard(m: ProgramMatcher.Match, today: LocalDate, intake: Intake?, onOpen: () -> Unit, onSource: (String) -> Unit) {
    val f = m.facts
    val (label, color) = when (m.verdict) {
        Verdict.Fits -> "Meets what we could compare" to Good
        Verdict.Gap -> "Something is missing" to Danger
        Verdict.Unknown -> (if (f.isSourced) "Check the points below" else "Not enough checked data") to InkMuted
    }
    Surface(
        shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, Outline),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onOpen),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color)
            Text(f.currentName ?: m.program.name, style = MaterialTheme.typography.titleMedium)
            Text("${m.program.university}, ${m.program.city}", style = MaterialTheme.typography.bodyMedium, color = InkMuted)
            Spacer(Modifier.height(8.dp))
            val next = Deadlines.nextMain(f.deadlines, today, intake)
            if (next != null) {
                KeyValue("Apply by", Deadlines.format(next.closes))
                Text(
                    "${Deadlines.daysText(Deadlines.daysBetween(today, next.closes)).replaceFirstChar(Char::uppercase)}, for ${next.intake}${if (next.confirmed) "" else ", expected"}",
                    style = MaterialTheme.typography.labelMedium, color = InkMuted,
                )
            }
            val via = ProgramFacts.viaLabel(f.applyVia)
            if (f.tuitionFloor != null) KeyValue("Tuition", f.tuitionText)
            else f.tuitionNote?.let { Text("Tuition: $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 4.dp)) }
            f.semesterContribution?.let { KeyValue("Semester fee", "About €$it") }
            via?.let { KeyValue("Apply through", it) }
            val missing = listOfNotNull(
                "deadline".takeIf { next == null },
                "tuition".takeIf { f.tuitionFloor == null && f.tuitionNote == null },
                "semester fee".takeIf { f.semesterContribution == null },
                "how to apply".takeIf { via == null },
            )
            if (missing.isNotEmpty()) {
                Text("Not known yet: ${missing.joinToString()}. Check the page linked below.", style = MaterialTheme.typography.labelMedium, color = InkMuted, modifier = Modifier.padding(top = 4.dp))
            }
            m.checks.forEach { c ->
                val (mark, tint) = when (c.state) {
                    State.Ok -> "Met" to Good
                    State.No -> "Missing" to Danger
                    State.Ask -> "Check" to Warn
                }
                Row(Modifier.padding(top = 6.dp)) {
                    Text(mark, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = tint, modifier = Modifier.width(58.dp))
                    Text("${c.label}: ${c.text}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                }
            }
            if (f.isSourced) f.background?.let { Text("Background: $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp)) }
            f.note?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = InkMuted, modifier = Modifier.padding(top = 6.dp)) }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusTag(f)
                if (m.program.isPrivate) Tag("Private", InkMuted)
            }
            TextButton(onClick = { onSource(f.source ?: m.program.website) }, contentPadding = PaddingValues(0.dp)) {
                Text(if (m.program.fromDaad && (f.source == null || f.status == FactStatus.Daad)) "Programme page on DAAD" else "Open official page", color = Primary)
            }
            if (m.program.fromDaad) DaadCredit()
        }
    }
}
