package com.bd2germany.app.ui.phrases

import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.data.phrases.Phrase
import com.bd2germany.app.data.phrases.PhraseCategory
import com.bd2germany.app.ui.components.ScreenScaffold
import com.bd2germany.app.ui.components.TtsHelpCard
import com.bd2germany.app.ui.components.rememberTextToSpeech
import com.bd2germany.app.ui.components.rememberVoiceMissing
import com.bd2germany.app.ui.programs.BrandChip
import com.bd2germany.app.ui.theme.InkMuted
import com.bd2germany.app.ui.theme.Outline
import com.bd2germany.app.ui.theme.Primary
import com.bd2germany.app.ui.theme.Warn
import java.util.Locale

private data class ShownPhrase(val category: PhraseCategory, val phrase: Phrase)

/** Everyday German sentences, filterable by situation, with pronunciation, English and Bangla. */
@Composable
fun PhrasesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = (context.applicationContext as BD2GermanyApplication).phraseRepository
    val categories by produceState<List<PhraseCategory>?>(initialValue = null) { value = repo.categories() }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }

    // German text-to-speech for the speaker buttons
    val ttsHandle = rememberTextToSpeech { engine ->
        engine.setLanguage(Locale.GERMANY)
        engine.setSpeechRate(0.85f)
    }
    val germanMissing = rememberVoiceMissing(ttsHandle, Locale.GERMANY)
    val speak: (String) -> Unit = { text ->
        val engine = ttsHandle.engine
        when {
            ttsHandle.failed ->
                Toast.makeText(context, "This phone has no text-to-speech engine. See the tip at the top.", Toast.LENGTH_LONG).show()
            engine == null -> Toast.makeText(context, "Speech isn't ready yet", Toast.LENGTH_SHORT).show()
            else -> {
                if (germanMissing) {
                    Toast.makeText(context, "No German voice installed, so this may sound wrong. See the tip at the top.", Toast.LENGTH_LONG).show()
                }
                engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "bd2g-phrase")
            }
        }
    }

    val all = categories
    val shown = remember(all, selected, query) {
        val q = query.trim().lowercase()
        all.orEmpty()
            .filter { selected == null || it.id == selected }
            .flatMap { c -> c.phrases.map { ShownPhrase(c, it) } }
            .filter { s ->
                q.isEmpty() || listOf(s.phrase.german, s.phrase.english, s.phrase.bangla).any { it.lowercase().contains(q) }
            }
    }

    ScreenScaffold(
        title = "German for daily life",
        subtitle = if (all == null) "Loading…" else "${shown.size} phrases · tap the speaker to listen",
        onBack = onBack,
        headerExtra = {
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search in German, English or Bangla") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = if (query.isNotEmpty()) {
                    { IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, contentDescription = "Clear") } }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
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

        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BrandChip("All situations", selected == null) { selected = null }
            all.forEach { c -> BrandChip(c.title, selected == c.id) { selected = if (selected == c.id) null else c.id } }
        }

        if (shown.isEmpty()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Outlined.SearchOff, contentDescription = null, tint = InkMuted, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(12.dp))
                Text("No phrases found", style = MaterialTheme.typography.titleMedium)
                Text("Try another word or situation.", style = MaterialTheme.typography.bodyMedium, color = InkMuted)
            }
            return@ScreenScaffold
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
        ) {
            item(key = "tts-help") {
                TtsHelpCard(handle = ttsHandle, languageName = "German", voiceMissing = germanMissing)
            }
            items(shown, key = { it.category.id + "|" + it.phrase.german }) { s ->
                PhraseCard(
                    phrase = s.phrase,
                    category = if (selected == null) s.category.title else null,
                    onSpeak = { speak(s.phrase.german) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun PhraseCard(phrase: Phrase, category: String?, onSpeak: () -> Unit, modifier: Modifier = Modifier) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)) }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, Outline),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = appear.value.coerceIn(0f, 1f)
                translationY = (1f - appear.value) * 16.dp.toPx()
            },
    ) {
        Row(Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                if (category != null) {
                    Text(category.uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.8.sp), color = Primary)
                    Spacer(Modifier.height(2.dp))
                }
                Text(phrase.german, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(3.dp))
                Text(
                    "/ ${phrase.pronunciation} /",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontStyle = FontStyle.Italic),
                    color = Warn,
                )
                Spacer(Modifier.height(4.dp))
                LangLine("EN", phrase.english)
                LangLine("BN", phrase.bangla)
            }
            IconButton(onClick = onSpeak) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = "Listen", tint = Primary, modifier = Modifier.size(18.dp)) }
            }
        }
    }
}

@Composable
private fun LangLine(tag: String, text: String) {
    Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.Top) {
        Text(
            tag,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = InkMuted,
            modifier = Modifier
                .padding(top = 2.dp)
                .width(20.dp),
        )
        Text(text, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp), color = InkMuted)
    }
}
