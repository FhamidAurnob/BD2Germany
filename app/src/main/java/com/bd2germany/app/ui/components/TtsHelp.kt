package com.bd2germany.app.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.bd2germany.app.ui.theme.Good
import com.bd2germany.app.ui.theme.InkMuted
import com.bd2germany.app.ui.theme.Primary
import com.bd2germany.app.ui.theme.Warn
import java.util.Locale

/** Google's free engine ("Speech Recognition & Synthesis"). It pronounces German and Bangla well. */
const val GOOGLE_TTS_PACKAGE = "com.google.android.tts"

/** The phone's text-to-speech engine, plus what we know about it, as Compose state. */
@Stable
class TtsHandle internal constructor() {
    /** Ready engine, or null while it starts (or if it failed). */
    var engine by mutableStateOf<TextToSpeech?>(null)
        internal set

    /** True when the phone has no working text-to-speech engine at all. */
    var failed by mutableStateOf(false)
        internal set

    /** Package of the engine in use, such as com.google.android.tts. */
    var enginePackage by mutableStateOf<String?>(null)
        internal set

    /** Human name of the engine in use, such as "AIService TTS". */
    var engineLabel by mutableStateOf<String?>(null)
        internal set

    val usesGoogleEngine: Boolean get() = enginePackage == GOOGLE_TTS_PACKAGE
}

/**
 * Creates a [TextToSpeech] tied to this screen. When the student comes back from another
 * app (for example after changing the engine or downloading a voice in Settings), the engine
 * is recreated so the new choice takes effect without restarting the app.
 */
@Composable
fun rememberTextToSpeech(onReady: (TextToSpeech) -> Unit = {}): TtsHandle {
    val context = LocalContext.current
    val handle = remember { TtsHandle() }
    val currentOnReady by rememberUpdatedState(onReady)
    var generation by remember { mutableIntStateOf(0) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        var wasStopped = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> wasStopped = true
                Lifecycle.Event.ON_START -> if (wasStopped) {
                    wasStopped = false
                    generation++
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(generation) {
        var tts: TextToSpeech? = null
        var disposed = false
        tts = TextToSpeech(context) { status ->
            val e = tts
            if (disposed) return@TextToSpeech
            if (status == TextToSpeech.SUCCESS && e != null) {
                currentOnReady(e)
                val pkg = e.defaultEngine
                handle.enginePackage = pkg
                handle.engineLabel = runCatching { e.engines.firstOrNull { it.name == pkg }?.label }.getOrNull()
                handle.failed = false
                handle.engine = e
            } else {
                handle.failed = true
            }
        }
        onDispose {
            disposed = true
            if (handle.engine === tts) handle.engine = null
            tts?.shutdown()
        }
    }
    return handle
}

/**
 * True when the engine is ready but has no usable voice for [locale]
 * (not supported, or supported but its voice data is not downloaded).
 * False while unknown, so the warning never flashes during start-up.
 */
@Composable
fun rememberVoiceMissing(handle: TtsHandle, locale: Locale): Boolean {
    val engine = handle.engine
    val failed = handle.failed
    return remember(engine, failed, locale) {
        when {
            failed -> true
            engine == null -> false
            else -> runCatching { engine.isLanguageAvailable(locale) < TextToSpeech.LANG_AVAILABLE }.getOrDefault(false)
        }
    }
}

/** Opens Settings › Text-to-speech output, falling back to the main Settings screen. */
fun openTtsSettings(context: Context) {
    val intents = listOf(
        Intent("com.android.settings.TTS_SETTINGS"),
        Intent(Settings.ACTION_SETTINGS),
    )
    for (intent in intents) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (e: ActivityNotFoundException) {
        } catch (e: SecurityException) {
        }
    }
}

/** Opens Google's "Speech Recognition & Synthesis" in the Play Store (or in the browser). */
fun openGoogleTtsInStore(context: Context) {
    val intents = listOf(
        Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$GOOGLE_TTS_PACKAGE")),
        Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$GOOGLE_TTS_PACKAGE")),
    )
    for (intent in intents) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (e: ActivityNotFoundException) {
        }
    }
}

/** The steps a student follows to get a good German (and Bangla) voice. Also used by the guide. */
val TTS_FIX_STEPS = listOf(
    "Install \"Speech Recognition & Synthesis\" by Google from the Play Store (free). Skip this if it is already installed.",
    "Open Settings › Text-to-speech output and set Preferred engine to \"Speech Recognition & Synthesis\" (it may be called Google).",
    "Tap the gear icon next to the engine › Install voice data › choose Deutsch (German) and download it. Download বাংলা (Bangla) too if you want Bangla read aloud.",
    "Come back to BD2Germany and tap the speaker again. The new voice is used straight away.",
)

/**
 * Help for students whose phone reads German badly or not at all.
 * When [voiceMissing] is true it opens by itself as a warning; otherwise it is a small
 * "Pronunciation sounds wrong?" row that opens when tapped.
 */
@Composable
fun TtsHelpCard(
    handle: TtsHandle,
    languageName: String,
    voiceMissing: Boolean,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val open = expanded || voiceMissing
    val tint = if (voiceMissing) Warn else Good

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.07f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.22f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !voiceMissing) { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.RecordVoiceOver, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (voiceMissing) "No $languageName voice on this phone" else "Pronunciation sounds wrong?",
                        style = MaterialTheme.typography.titleSmall,
                        color = tint,
                    )
                    Text(
                        if (voiceMissing) "The speaker will be silent or sound wrong until you add one. It takes 2 minutes."
                        else "Fix it with Google's free voice in 2 minutes.",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkMuted,
                    )
                }
                if (!voiceMissing) {
                    Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null, tint = tint)
                }
            }

            AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
                    val label = handle.engineLabel
                    if (label != null && !handle.usesGoogleEngine) {
                        Text(
                            "Your phone is using \"$label\". Many phones ship an engine that reads German like English.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    TTS_FIX_STEPS.forEachIndexed { i, step ->
                        Row(Modifier.padding(vertical = 3.dp)) {
                            Text("${i + 1}.", style = MaterialTheme.typography.bodyMedium, color = tint, modifier = Modifier.width(20.dp))
                            Text(step, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Text(
                        "On Samsung or Xiaomi the setting may be under General management (or Additional settings) › Languages & input › Text-to-speech.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    TtsFixButtons(tint)
                }
            }
        }
    }
}

/** The two actions students need: get Google's engine, and open text-to-speech settings. */
@Composable
fun TtsFixButtons(tint: Color = Primary, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { openGoogleTtsInStore(context) },
            border = BorderStroke(1.dp, tint.copy(alpha = 0.5f)),
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Outlined.Shop, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Get engine", color = tint)
        }
        Button(
            onClick = { openTtsSettings(context) },
            colors = ButtonDefaults.buttonColors(containerColor = tint),
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Open settings")
        }
    }
}
