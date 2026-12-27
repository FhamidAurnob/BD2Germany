package com.bd2germany.app.ui.deadlines

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.data.applications.AppStatus
import com.bd2germany.app.data.applications.TrackedApplication
import com.bd2germany.app.data.programs.Program
import com.bd2germany.app.data.programs.ProgramDetails
import com.bd2germany.app.data.programs.ProgramFacts
import com.bd2germany.app.data.reminders.Reminder
import com.bd2germany.app.data.reminders.ReminderAlarm
import com.bd2germany.app.domain.Deadlines
import com.bd2germany.app.ui.components.DaadCredit
import com.bd2germany.app.ui.components.Picker
import com.bd2germany.app.ui.components.ScreenScaffold
import com.bd2germany.app.ui.components.SwitchRow
import com.bd2germany.app.ui.finder.StatusTag
import com.bd2germany.app.ui.programs.InfoCard
import com.bd2germany.app.ui.programs.KeyValue
import com.bd2germany.app.ui.programs.Tag
import com.bd2germany.app.ui.theme.Danger
import com.bd2germany.app.ui.theme.Good
import com.bd2germany.app.ui.theme.InkMuted
import com.bd2germany.app.ui.theme.OnPrimary
import com.bd2germany.app.ui.theme.Outline
import com.bd2germany.app.ui.theme.Primary
import com.bd2germany.app.ui.theme.Warn
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MonthName: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

/** uni-assist needs 4 to 6 weeks and advises applying about 8 weeks before the deadline. */
private const val UNI_ASSIST_LEAD_DAYS = 56L

private data class Item(
    val key: String,
    val programId: String?,
    val name: String,
    val university: String,
    val intake: String,
    val closes: LocalDate,
    /** Null for a date the student typed in My applications. */
    val dated: Deadlines.Dated?,
    val facts: ProgramFacts?,
    val fromDaad: Boolean = false,
    val url: String = "",
) {
    /** Written by the student, here or on the website's dashboard. */
    val isOwn: Boolean get() = key.startsWith(Reminder.OWN)
}

private fun buildItems(
    programs: List<Program>, details: ProgramDetails, apps: List<TrackedApplication>, saved: Set<String>, reminders: List<Reminder>, today: LocalDate,
    intake: Deadlines.IntakeYear?, via: String?, subject: String?, mine: Boolean, estimates: Boolean,
): List<Item> {
    val own = saved + apps.mapNotNull { it.programId }
    val match = details.subjects.firstOrNull { it.id == subject }?.match
    val out = mutableListOf<Item>()
    for (p in programs) {
        val f = details.factsFor(p)
        if (f.deadlines.isEmpty() || f.discontinued || (!f.isSourced && !estimates) || (mine && p.id !in own)) continue
        val name = f.currentName ?: p.name
        if (match != null && !match.containsMatchIn("${p.field} $name".lowercase(Locale.ENGLISH))) continue
        for (d in f.deadlines) {
            if ((via != null && d.via != via) || (intake != null && d.semester != intake.semester)) continue
            val dated = if (intake != null) Deadlines.datesFor(d, intake.year) else Deadlines.next(d, today)
            if (dated.closes < today) continue
            out += Item("${p.id}|${d.semester.name}${dated.startYear}|${dated.closes}", p.id, name, "${p.university}, ${p.city}", dated.intake, dated.closes, dated, f, p.fromDaad, f.source ?: p.website)
        }
    }
    // Dates the student typed in My applications.
    if (via == null && subject == null) {
        for (a in apps) {
            if (a.status == AppStatus.Applied || a.status == AppStatus.Admitted || a.status == AppStatus.Rejected) continue
            if (intake != null && a.intake != intake.semester.name) continue
            val date = Deadlines.parse(a.deadline, today)?.takeIf { it >= today } ?: continue
            if (out.any { it.programId != null && it.programId == a.programId && it.closes == date }) continue
            out += Item("app|${a.id}|$date", a.programId, a.program.ifBlank { a.university }, a.university, a.intake, date, null, null)
        }
    }
    if (via == null && subject == null && intake == null) {
        reminders.filter { it.isOwn && it.date >= today }.mapTo(out) { Item(it.key, null, it.title, "Your reminder", "", it.date, null, null) }
    }
    return out.sortedWith(compareBy<Item> { it.closes }.thenBy { it.name })
}

/** Upcoming application deadlines with countdown, month calendar and phone reminders. */
@Composable
fun DeadlinesScreen(onBack: () -> Unit, onOpenProgram: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as BD2GermanyApplication
    val today = remember { LocalDate.now() }
    val loaded by produceState<Pair<List<Program>, ProgramDetails>?>(initialValue = null) { value = app.programRepository.all() to app.programRepository.details() }
    val apps by app.applicationRepository.applications.collectAsState(initial = emptyList())
    val saved by app.programRepository.savedIds.collectAsState(initial = emptySet())
    val reminders by app.reminderRepository.reminders.collectAsState()
    val intakes = remember { Deadlines.upcomingIntakes(today) }

    var intakeIndex by rememberSaveable { mutableStateOf(-1) }
    var via by rememberSaveable { mutableStateOf<String?>(null) }
    var subject by rememberSaveable { mutableStateOf<String?>(null) }
    var mine by rememberSaveable { mutableStateOf(false) }
    var estimates by rememberSaveable { mutableStateOf(false) }

    val all = remember(loaded, apps, saved, reminders, intakeIndex, via, subject, mine, estimates) {
        val (programs, details) = loaded ?: return@remember emptyList()
        buildItems(programs, details, apps, saved, reminders, today, intakes.getOrNull(intakeIndex), via, subject, mine, estimates)
    }
    var month by remember(all) { mutableStateOf(YearMonth.from(all.firstOrNull()?.closes ?: today)) }
    var day by remember(all) { mutableStateOf<LocalDate?>(null) }
    val shown = if (day == null) all else all.filter { it.closes == day }

    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) Toast.makeText(context, "Allow notifications for BD2Germany in your phone's settings to get reminders", Toast.LENGTH_LONG).show()
    }
    val announce: (Boolean) -> Unit = { on ->
        when {
            !on -> Toast.makeText(context, "Reminder removed", Toast.LENGTH_SHORT).show()
            ReminderAlarm.canNotify(context) -> Toast.makeText(context, "We'll remind you 30, 14, 7 and 1 days before", Toast.LENGTH_SHORT).show()
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> Toast.makeText(context, "Turn on notifications for BD2Germany in your phone's settings to get reminders", Toast.LENGTH_LONG).show()
        }
    }
    val toggle: (Item) -> Unit = { item ->
        val via = ProgramFacts.viaLabel(item.dated?.deadline?.via)
        val reminder = Reminder(item.key, "${item.name}, ${item.university}", item.closes, via = via, url = item.url, expected = item.dated?.confirmed == false)
        announce(app.reminderRepository.toggle(reminder))
    }
    var adding by rememberSaveable { mutableStateOf(false) }
    if (adding) {
        AddReminderDialog(today, onDismiss = { adding = false }) { text, date ->
            adding = false
            announce(app.reminderRepository.addOwn(text, date))
        }
    }

    ScreenScaffold(
        title = "Deadline tracker",
        subtitle = if (loaded == null) "Loading…" else "${all.size} upcoming, ${reminders.count { it.date >= today }} reminders set",
        onBack = onBack,
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        ) {
            item(key = "filters") {
                InfoCard(Icons.Outlined.FilterList, "Filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Picker("Start semester", intakeIndex, listOf(-1 to "All upcoming") + intakes.mapIndexed { i, x -> i to x.label }, { intakeIndex = it }, Modifier.weight(1f))
                            Picker("Deadline type", via, listOf(null to "All types", "uni-assist" to "uni-assist", "direct" to "Direct application"), { via = it }, Modifier.weight(1f))
                        }
                        Picker("Subject area", subject, listOf<Pair<String?, String>>(null to "All subjects") + loaded?.second?.subjects.orEmpty().map { it.id to it.label }, { subject = it })
                        SwitchRow("Only saved and my applications", mine) { mine = it }
                        SwitchRow("Include unchecked estimates", estimates) { estimates = it }
                    }
                }
            }
            item(key = "calendar") {
                InfoCard(Icons.Outlined.CalendarMonth, "Calendar") {
                    MonthCalendar(month, today, day, all.groupingBy { it.closes }.eachCount(), onMonth = { month = it }, onDay = { day = if (day == it) null else it })
                }
            }
            item(key = "own") {
                TextButton(onClick = { adding = true }) { Text("Add your own reminder", color = Primary) }
            }
            // Reminders can arrive from the website before this phone was asked for permission.
            if (reminders.any { it.date >= today } && !ReminderAlarm.canNotify(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item(key = "permission") {
                    TextButton(onClick = { askPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Allow notifications to get your reminders on this phone", color = Danger) }
                }
            }
            if (day != null) {
                item(key = "day") { TextButton(onClick = { day = null }) { Text("Show all dates", color = Primary) } }
            }
            if (loaded != null && shown.isEmpty()) {
                item(key = "empty") { Text("No upcoming deadlines match these filters.", style = MaterialTheme.typography.bodyMedium, color = InkMuted) }
            }
            items(shown, key = { it.key }) { item ->
                DeadlineCard(item, today, reminders.any { it.key == item.key }, onToggle = { toggle(item) }, onOpen = item.programId?.let { id -> { onOpenProgram(id) } })
            }
            item(key = "note") {
                Text(
                    "Dates are for non-EU applicants. \"Expected\" means the university publishes this date every year but has not named your intake. Confirm every date on the official page. " +
                        "For uni-assist, send your documents about 8 weeks before the deadline, because checking usually takes 4 to 6 weeks. Programmes whose dates we don't know yet are not listed here; the programme finder shows them all.",
                    style = MaterialTheme.typography.labelMedium, color = InkMuted,
                )
            }
        }
    }
}

@Composable
private fun AddReminderDialog(today: LocalDate, onDismiss: () -> Unit, onAdd: (String, LocalDate) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var dateText by rememberSaveable { mutableStateOf("") }
    val date = Deadlines.parse(dateText, today)?.takeIf { it >= today }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add your own reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(text, { if (it.length <= 120) text = it }, label = { Text("What, e.g. Book IELTS test") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    dateText, { dateText = it }, label = { Text("Date, e.g. 15 Jan 2027") }, singleLine = true,
                    supportingText = { if (dateText.isNotBlank()) Text(date?.let { Deadlines.format(it) } ?: "Type a date from today on, such as 15 Jan 2027") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { date?.let { onAdd(text.trim(), it) } }, enabled = date != null && text.isNotBlank()) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun MonthCalendar(month: YearMonth, today: LocalDate, selected: LocalDate?, counts: Map<LocalDate, Int>, onMonth: (YearMonth) -> Unit, onDay: (LocalDate) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onMonth(month.minusMonths(1)) }, enabled = month > YearMonth.from(today)) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous month")
            }
            Text(month.format(MonthName), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            IconButton(onClick = { onMonth(month.plusMonths(1)) }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next month") }
        }
        Row {
            listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su").forEach {
                Text(it, style = MaterialTheme.typography.labelMedium, color = InkMuted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        val blanks = month.atDay(1).dayOfWeek.value - 1 // weeks start on Monday
        val cells: List<LocalDate?> = List(blanks) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
        cells.chunked(7).forEach { week ->
            Row {
                week.forEach { date -> DayCell(date, date == today, date != null && date == selected, counts[date] ?: 0, onDay, Modifier.weight(1f)) }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        val total = counts.filterKeys { YearMonth.from(it) == month }.values.sum()
        Text(
            if (total == 0) "No deadlines this month." else "$total deadline${if (total == 1) "" else "s"} this month. Tap a marked day to see them.",
            style = MaterialTheme.typography.labelMedium, color = InkMuted, modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun DayCell(date: LocalDate?, isToday: Boolean, isSelected: Boolean, count: Int, onDay: (LocalDate) -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(8.dp)
    var m = modifier.padding(2.dp).height(44.dp).clip(shape)
    if (isToday) m = m.border(1.dp, InkMuted, shape)
    if (date != null && count > 0) {
        m = m.background(if (isSelected) Primary else Primary.copy(alpha = 0.16f))
            .clickable { onDay(date) }
            .semantics { contentDescription = "${Deadlines.format(date)}, $count deadline${if (count == 1) "" else "s"}" }
    }
    Box(m, contentAlignment = Alignment.Center) {
        if (date != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val color = if (isSelected) OnPrimary else MaterialTheme.colorScheme.onSurface
                Text("${date.dayOfMonth}", style = MaterialTheme.typography.bodyMedium, fontWeight = if (count > 0) FontWeight.Bold else FontWeight.Normal, color = color)
                if (count > 0) Text("$count", style = MaterialTheme.typography.labelMedium, color = color)
            }
        }
    }
}

@Composable
private fun DeadlineCard(item: Item, today: LocalDate, reminderOn: Boolean, onToggle: () -> Unit, onOpen: (() -> Unit)?) {
    val left = Deadlines.daysBetween(today, item.closes)
    val color = if (left <= 14) Danger else if (left <= 45) Warn else MaterialTheme.colorScheme.onSurface
    val shape = RoundedCornerShape(12.dp)
    Surface(
        shape = shape, color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, Outline),
        modifier = Modifier.fillMaxWidth().clip(shape).then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier),
    ) {
        Row(Modifier.padding(16.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp)) {
                Text("$left", style = MaterialTheme.typography.headlineMedium, color = color)
                Text(if (left == 1L) "day left" else "days left", style = MaterialTheme.typography.labelMedium, color = InkMuted)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium)
                Text(item.university, style = MaterialTheme.typography.bodyMedium, color = InkMuted)
                val d = item.dated
                if (d != null) KeyValue("Opens", d.opens?.let { Deadlines.format(it) } ?: "Not known")
                KeyValue(
                    d?.deadline?.label ?: when (d?.deadline?.via) {
                        "uni-assist" -> "uni-assist deadline"
                        "direct" -> "Direct application"
                        else -> if (item.isOwn) "On" else "Closes"
                    },
                    Deadlines.format(item.closes),
                )
                if (item.intake.isNotEmpty()) KeyValue("For", item.intake)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                    if (d == null) {
                        if (!item.isOwn) Tag("Your own date", InkMuted)
                    } else {
                        if (item.facts?.isSourced == true) Tag(if (d.confirmed) "Named for this intake" else "Expected", if (d.confirmed) Good else Warn)
                        else item.facts?.let { StatusTag(it) }
                    }
                }
                if (item.facts?.isSourced == true) Row(Modifier.padding(top = 6.dp)) { StatusTag(item.facts) }
                if (d?.deadline?.via == "uni-assist" && left <= 120) {
                    val send = item.closes.minusDays(UNI_ASSIST_LEAD_DAYS)
                    Text(
                        if (send >= today) "Send documents to uni-assist by about ${Deadlines.format(send)}" else "Send documents to uni-assist now",
                        style = MaterialTheme.typography.labelMedium, color = InkMuted, modifier = Modifier.padding(top = 6.dp),
                    )
                }
                if (item.facts?.applyVia == "vpd") {
                    Text("Request your VPD from uni-assist about 8 weeks earlier", style = MaterialTheme.typography.labelMedium, color = InkMuted, modifier = Modifier.padding(top = 6.dp))
                }
                if (item.fromDaad) DaadCredit()
            }
            IconButton(onClick = onToggle) {
                Icon(
                    if (item.isOwn) Icons.Outlined.DeleteOutline else if (reminderOn) Icons.Filled.NotificationsActive else Icons.Outlined.NotificationsNone,
                    contentDescription = if (item.isOwn) "Remove reminder" else if (reminderOn) "Turn reminder off" else "Remind me",
                    tint = if (reminderOn && !item.isOwn) Primary else InkMuted,
                )
            }
        }
    }
}
