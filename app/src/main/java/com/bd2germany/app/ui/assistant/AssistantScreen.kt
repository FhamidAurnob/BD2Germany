package com.bd2germany.app.ui.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.data.assistant.AssistantReply
import com.bd2germany.app.data.assistant.AssistantState
import com.bd2germany.app.data.assistant.AssistantTurn
import com.bd2germany.app.data.assistant.DAILY_ANSWERS
import com.bd2germany.app.data.programs.Program
import com.bd2germany.app.domain.AssistantMode
import com.bd2germany.app.domain.AssistantSearch
import com.bd2germany.app.domain.OfficialFact
import com.bd2germany.app.ui.components.DaadCredit
import com.bd2germany.app.ui.components.GradientButton
import com.bd2germany.app.ui.components.ScreenScaffold
import com.bd2germany.app.ui.programs.BrandChip
import com.bd2germany.app.ui.programs.InfoCard
import com.bd2germany.app.ui.theme.BdGreen
import com.bd2germany.app.ui.theme.InkMuted
import com.bd2germany.app.ui.theme.Outline
import com.bd2germany.app.ui.web.LocalOpenWeb
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** What the student is typing. In memory only, not in saved state, which Android writes to storage. */
class AssistantDraft : ViewModel() {
    var mode by mutableStateOf(AssistantMode.Ask)
    var question by mutableStateOf("")
    var doc by mutableStateOf("")
}

private class Hint(val question: String, val doc: String = "", val examples: List<String> = emptyList())

private fun hint(mode: AssistantMode) = when (mode) {
    AssistantMode.Ask -> Hint(
        "e.g. How much money do I need in the blocked account?",
        examples = listOf("What documents do I need for the student visa?", "What is a VPD and how long does it take?", "My visa was refused. What can I do?", "আমি কি পড়াশোনার পাশাপাশি কাজ করতে পারব?"),
    )
    AssistantMode.Cv -> Hint("Which programme is it for? (optional)", doc = "Paste the text of your CV here")
    AssistantMode.Letter -> Hint("Is it for a university or for the visa? Which programme? (optional)", doc = "Paste your motivation letter here")
    AssistantMode.Rejection -> Hint("What would you like to know? (optional)", doc = "Paste the rejection letter or email here, in German or English")
    AssistantMode.Programs -> Hint(
        "Your subject, CGPA, IELTS and the intake you want",
        examples = listOf("I have a BSc in Computer Science, CGPA 3.4, IELTS 7. Which master's fits?", "Master's in textile engineering, CGPA 3.1, IELTS 6.5"),
    )
}

private val Warning = Color(0xFFB45309)
private val LinkBlue = Color(0xFF1D4ED8)

/** Answers about studying in Germany. Official facts and AI advice are always shown apart. */
@Composable
fun AssistantScreen(onBack: () -> Unit, onOpenProgram: (String) -> Unit, onOpenGuide: (String) -> Unit, draft: AssistantDraft = viewModel()) {
    val repo = (LocalContext.current.applicationContext as BD2GermanyApplication).assistantRepository
    val state by repo.state.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    val list = rememberLazyListState()

    LaunchedEffect(Unit) { repo.refreshStatus() }
    // Show the start of the newest answer, both when it is asked and when it arrives.
    LaunchedEffect(state.turns.size, state.busy) { if (state.turns.isNotEmpty()) list.animateScrollToItem(state.turns.lastIndex) }

    fun send(question: String) {
        focus.clearFocus()
        repo.ask(draft.mode, question, draft.doc)
        draft.question = ""
    }

    ScreenScaffold(
        title = "Study assistant",
        subtitle = "Ask in English or Bangla",
        onBack = onBack,
        actions = {
            if (state.turns.isNotEmpty() && !state.busy) {
                IconButton(onClick = { repo.clear(); draft.doc = "" }) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear chat", tint = Color.White) }
            }
        },
    ) {
        LazyColumn(
            state = list,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            items(state.turns, key = { it.id }) { Turn(it, onOpenProgram, onOpenGuide) }
            item(key = "form") { AskForm(draft, state, ::send) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AskForm(draft: AssistantDraft, state: AssistantState, onSend: (String) -> Unit) {
    val mode = draft.mode
    val hint = hint(mode)
    var missing by remember(mode) { mutableStateOf(false) }

    InfoCard(Icons.Outlined.QuestionAnswer, "What do you need?") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistantMode.entries.forEach { m -> BrandChip(m.label, m == mode) { draft.mode = m } }
        }
        Spacer(Modifier.height(10.dp))
        if (mode.needsDoc) {
            Field(draft.doc, hint.doc, lines = 6..12, max = AssistantSearch.MAX_DOC, error = missing) { draft.doc = it; missing = false }
            Small("Delete your name and address first. We remove email addresses, phone numbers and ID numbers we recognise before anything is sent.")
            Spacer(Modifier.height(10.dp))
        }
        Field(draft.question, hint.question, lines = 2..5, max = AssistantSearch.MAX_QUESTION, error = missing && !mode.needsDoc) { draft.question = it; missing = false }
        if (missing) Text(if (mode.needsDoc) "Paste your text first." else "Type a question first.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(12.dp))
        GradientButton(
            text = if (mode.needsDoc) "Get feedback" else "Ask",
            loading = state.busy,
            onClick = { if ((if (mode.needsDoc) draft.doc else draft.question).isBlank()) missing = true else onSend(draft.question) },
        )
        if (hint.examples.isNotEmpty() && !state.busy) {
            Spacer(Modifier.height(12.dp))
            Small("Or try one of these")
            hint.examples.forEach { x -> LinkText(x) { onSend(x) } }
        }
        Spacer(Modifier.height(10.dp))
        if (state.checked) {
            val service = state.service
            if (service != null) Small("${state.left} of $DAILY_ANSWERS AI answers left today on this phone.")
            Small(
                if (service != null) "Your text goes to $service, which writes the answer. BD2Germany does not store it. This chat disappears when you close the app."
                else "The AI is not available right now. You still get matching facts from official sources and our guides.",
            )
        }
    }
}

@Composable
private fun Turn(turn: AssistantTurn, onOpenProgram: (String) -> Unit, onOpenGuide: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = RoundedCornerShape(20.dp), color = BdGreen.copy(alpha = 0.10f), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text(turn.mode.label, style = MaterialTheme.typography.labelMedium, color = InkMuted)
                if (turn.question.isNotEmpty()) Text(turn.question, style = MaterialTheme.typography.bodyLarge)
                if (turn.docWords > 0) Small("Your text, ${turn.docWords} word${if (turn.docWords == 1) "" else "s"}")
                if (turn.removed.isNotEmpty()) Small("Removed before sending: ${turn.removed}")
            }
        }
        val reply = turn.reply
        if (reply == null) {
            Row(Modifier.padding(8.dp).semantics { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = BdGreen, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Text("Checking the sources and writing an answer…", style = MaterialTheme.typography.bodyMedium, color = InkMuted)
            }
        } else {
            Answer(turn.mode, reply, onOpenProgram, onOpenGuide)
        }
    }
}

@Composable
private fun Answer(mode: AssistantMode, reply: AssistantReply, onOpenProgram: (String) -> Unit, onOpenGuide: (String) -> Unit) {
    reply.notice?.let { Notice(it) }
    if (reply.facts.isNotEmpty()) {
        InfoCard(Icons.Outlined.Verified, "Confirmed by official sources") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { reply.facts.forEach { Fact(it) } }
        }
    } else if (mode == AssistantMode.Ask || mode == AssistantMode.Rejection) {
        Notice("We have no official source for this in our list. Confirm it with the university, uni-assist or the embassy.")
    }
    if (reply.advice.isNotEmpty()) {
        InfoCard(Icons.Outlined.AutoAwesome, "Guidance from the AI") {
            Column {
                SelectionContainer { Column { AdviceText(reply.advice) } }
                if (reply.unmatched.isNotEmpty()) {
                    val many = reply.unmatched.size > 1
                    Notice("Not found in our sources: ${reply.unmatched.joinToString()}. Check ${if (many) "these figures" else "this figure"} before you rely on ${if (many) "them" else "it"}.")
                    Spacer(Modifier.height(8.dp))
                }
                Small("Written by AI (${reply.service}). It can be wrong, so check before you act.")
            }
        }
    }
    if (reply.programs.isNotEmpty()) {
        Programs(Icons.Outlined.School, "Programmes to look at", reply.programs, "Open a programme to see which details were checked and which are estimates.", onOpenProgram)
    }
    if (reply.more.isNotEmpty()) {
        Programs(
            Icons.Outlined.Search, if (reply.programs.isEmpty()) "Matches from programme search" else "More matches from programme search", reply.more,
            "Found by searching our list for your words, not chosen by AI. Check the details on the university's page.", onOpenProgram,
        )
    }
    if (reply.guides.isNotEmpty()) {
        InfoCard(Icons.AutoMirrored.Outlined.MenuBook, "From our guides") {
            Column { reply.guides.forEach { g -> LinkText("${g.guide}: ${g.title}") { onOpenGuide(g.guideId) } } }
        }
    }
}

private val factDate = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK)

@Composable
private fun Fact(fact: OfficialFact) {
    val openWeb = LocalOpenWeb.current
    val uri = LocalUriHandler.current
    val read = remember(fact) { runCatching { LocalDate.parse(fact.checked) }.getOrNull() }
    Column {
        SelectionContainer {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("${fact.title}. ") }
                    append(fact.text)
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        // The in-app browser can't show PDF files, so the phone's own app opens those.
        LinkText(fact.publisher) { if (fact.url.endsWith(".pdf")) runCatching { uri.openUri(fact.url) } else openWeb(fact.url, fact.publisher) }
        if (read != null) {
            Small("Read on ${read.format(factDate)}")
            if (ChronoUnit.DAYS.between(read, LocalDate.now()) > STALE_DAYS) Notice("May be out of date, check the page.")
        }
    }
}

private const val STALE_DAYS = 120

@Composable
private fun Programs(icon: ImageVector, title: String, programs: List<Program>, note: String, onOpen: (String) -> Unit) {
    InfoCard(icon, title) {
        Column {
            programs.forEach { p ->
                Column(Modifier.fillMaxWidth().clickable { onOpen(p.id) }.padding(vertical = 6.dp)) {
                    Text(p.name, style = MaterialTheme.typography.labelLarge, color = LinkBlue)
                    Small("${p.university}, ${p.city}${if (p.fromDaad) " · Source: DAAD" else ""}")
                }
            }
            Small(note)
            if (programs.any { it.fromDaad }) DaadCredit()
        }
    }
}

private val bullet = Regex("""^(?:[-*•]|(\d+[.)]))\s+(.*)$""")

/** The little formatting the AI uses: paragraphs, lists and bold words. */
@Composable
private fun ColumnScope.AdviceText(text: String) {
    text.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
        val item = bullet.find(line)
        if (item != null) {
            Row(Modifier.padding(start = 4.dp, bottom = 6.dp)) {
                Text(item.groupValues[1].ifEmpty { "•" }, style = MaterialTheme.typography.bodyMedium, color = BdGreen, modifier = Modifier.width(22.dp))
                Text(bold(item.groupValues[2]), style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            Text(bold(line.trimStart('#').trim()), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 8.dp))
        }
    }
}

private fun bold(text: String) = buildAnnotatedString {
    val parts = text.split("**")
    parts.forEachIndexed { i, part ->
        // An unmatched ** at the end is dropped without making the rest bold.
        if (i % 2 == 1 && i < parts.lastIndex) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(part) } else append(part)
    }
}

@Composable
private fun Notice(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = Warning,
        modifier = Modifier
            .fillMaxWidth()
            .background(Warning.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
            .padding(12.dp),
    )
}

@Composable
private fun Small(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = InkMuted, modifier = Modifier.padding(top = 4.dp))

@Composable
private fun LinkText(text: String, onClick: () -> Unit) = Text(
    text,
    style = MaterialTheme.typography.labelLarge,
    color = LinkBlue,
    modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
)

@Composable
private fun Field(value: String, hint: String, lines: IntRange, max: Int, error: Boolean, onChange: (String) -> Unit) = OutlinedTextField(
    value = value,
    onValueChange = { onChange(it.take(max)) },
    placeholder = { Text(hint, color = InkMuted) },
    minLines = lines.first,
    maxLines = lines.last,
    isError = error,
    shape = RoundedCornerShape(16.dp),
    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BdGreen, unfocusedBorderColor = Outline, cursorColor = BdGreen),
    modifier = Modifier.fillMaxWidth(),
)
