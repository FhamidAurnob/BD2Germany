package com.bd2germany.app.ui.about

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Source
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.data.remote.DataUpdater
import com.bd2germany.app.ui.components.ScreenScaffold
import com.bd2germany.app.ui.theme.Accent
import com.bd2germany.app.ui.theme.InkMuted
import com.bd2germany.app.ui.theme.LightPalette
import com.bd2germany.app.ui.theme.Navy
import com.bd2germany.app.ui.theme.Outline
import com.bd2germany.app.ui.theme.Primary
import com.bd2germany.app.ui.theme.RedOnNavy
import com.bd2germany.app.ui.web.LocalOpenWeb
import com.bd2germany.app.update.UpdateConfig
import com.bd2germany.app.update.UpdateState
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** About the app: who made it, what it does, where the data comes from and what it can't promise. */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val openWeb = LocalOpenWeb.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "—"
    }

    ScreenScaffold(title = "About", subtitle = "BD2Germany · version $version", onBack = onBack) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            HeroCard()
            Appear(1) {
                Section(Icons.Outlined.Favorite, Primary, "Why this app") {
                    Body(
                        "Applying to Germany from Bangladesh means juggling uni-assist, VPD, ECTS, blocked accounts, the visa portal and a new language. " +
                            "BD2Germany puts the tools and steps in one place, for every subject: engineering, business, environmental science, languages, social sciences and more.",
                    )
                }
            }
            Appear(2) {
                Section(Icons.Outlined.Info, Primary, "What's inside") {
                    listOf(
                        "Programme and university search with winter/summer intakes",
                        "Interactive Germany map with your location, nearest universities and city costs",
                        "Study assistant: answers from official sources, with AI feedback on your CV and letters",
                        "VPD grade calculator and ECTS matcher",
                        "Admission chance estimate",
                        "Step-by-step guides, including the visa portal (CSP)",
                        "German for daily life with pronunciation, English and Bangla",
                        "My applications: your list of favourites and progress",
                        "Live translator by typing, voice and camera",
                    ).forEach { Bullet(it) }
                }
            }
            Appear(3) {
                Section(Icons.Outlined.Source, Primary, "Data and credits") {
                    Bullet("University list: Hipolabs world universities list (MIT licence)")
                    Bullet("City data: GeoNames (CC BY 4.0)")
                    Bullet("Map: © OpenStreetMap contributors (ODbL), shown with osmdroid (Apache 2.0); public transport map: ÖPNVKarte by memomaps.de (CC BY-SA)")
                    Bullet("Translation and text recognition: Google ML Kit, on the phone")
                    Bullet("Visa information: German Embassy Dhaka, plus tips shared by students in the SiGBa community")
                    Bullet("Most programmes: DAAD International Programmes database, used with DAAD's permission")
                    Bullet("Typeface: Barlow by Jeremy Tribby (SIL Open Font License)")
                    Bullet("Programme details were compiled for this pilot and must be checked on each university's website")
                    Spacer(Modifier.height(6.dp))
                    LinkRow("DAAD International Programmes database") {
                        openWeb("https://www.daad.de/international-programmes", "DAAD programmes")
                    }
                    LinkRow("German Embassy Dhaka: visa information") {
                        openWeb("https://dhaka.diplo.de/bd-en/service/2685884-2685884", "German Embassy Dhaka")
                    }
                }
            }
            Appear(4) {
                Section(Icons.Outlined.Lock, Primary, "Your privacy") {
                    Body("Without an account, everything you save stays on this phone. If you sign in, your email address, saved programmes, applications, checklist, reminders, German grade and chances profile are also kept in your account, so you can use them on the website and on another phone. Google Firebase stores them in Frankfurt. You can delete your account at any time from the account page.")
                    Spacer(Modifier.height(8.dp))
                    Body("What you ask the study assistant is sent to the AI service named on its page, which writes the answer. BD2Germany does not store it.")
                }
            }
            Appear(5) { UpdatesSection() }
            Appear(6) {
                Section(Icons.Outlined.WarningAmber, Primary, "Please note") {
                    Body(
                        "BD2Germany is an independent student project. It is not affiliated with DAAD, uni-assist, the German Embassy or any university. " +
                            "Rules, fees and deadlines change often: always confirm on the official websites before you act.",
                    )
                }
            }
            Text(
                buildAnnotatedString {
                    append("Made with ")
                    withStyle(SpanStyle(color = Accent)) { append("♥") }
                    append(" by ")
                    withStyle(SpanStyle(color = Primary)) { append("Fhamid") }
                    append(" for students from Bangladesh")
                },
                style = MaterialTheme.typography.labelLarge,
                color = InkMuted,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

/** Version, data freshness and a button that checks for both kinds of updates. */
@Composable
private fun UpdatesSection() {
    val app = LocalContext.current.applicationContext as BD2GermanyApplication
    val scope = rememberCoroutineScope()
    val appState by app.appUpdater.state.collectAsStateWithLifecycle()
    var dataUpdatedAt by remember { mutableStateOf(app.dataFiles.lastUpdatedAt) }
    var dataMessage by remember { mutableStateOf<String?>(null) }
    var checkingData by remember { mutableStateOf(false) }

    Section(Icons.Outlined.SystemUpdate, Primary, "Updates") {
        Body(
            "New programmes, universities, guides, phrases and map places download by themselves when you're online. " +
                "New app versions are offered here and when you open the app.",
        )
        Spacer(Modifier.height(8.dp))
        val dataLine = if (dataUpdatedAt > 0) {
            "Data last updated: " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(dataUpdatedAt))
        } else {
            "Data: the version that came with the app"
        }
        Text(dataLine, style = MaterialTheme.typography.bodySmall, color = InkMuted)
        dataMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = InkMuted) }
        Spacer(Modifier.height(10.dp))
        val busy = checkingData || appState == UpdateState.Checking || appState is UpdateState.Downloading
        OutlinedButton(
            enabled = !busy,
            onClick = {
                checkingData = true
                dataMessage = null
                app.appUpdater.check(manual = true)
                scope.launch {
                    dataMessage = when (val r = app.dataUpdater.check(force = true)) {
                        is DataUpdater.Result.Updated -> "Downloaded new data (${r.files.size} file${if (r.files.size == 1) "" else "s"})."
                        DataUpdater.Result.UpToDate, DataUpdater.Result.Skipped -> "Your data is up to date."
                        is DataUpdater.Result.Failed -> "Couldn't check data now. Are you online?"
                    }
                    dataUpdatedAt = app.dataFiles.lastUpdatedAt
                    checkingData = false
                }
            },
        ) { Text(if (busy) "Checking…" else "Check for updates") }
        Spacer(Modifier.height(6.dp))
        val uriHandler = LocalUriHandler.current
        TextButton(onClick = { runCatching { uriHandler.openUri(UpdateConfig.RELEASES_PAGE_URL) } }) {
            Text("Download latest version (GitHub)")
        }
        Text(
            "If the update check doesn't work, download the newest APK from this page and open it. " +
                "It installs over this app and keeps your account and saved data.",
            style = MaterialTheme.typography.bodySmall,
            color = InkMuted,
        )
    }
}

@Composable
private fun HeroCard() {
    val loop = rememberInfiniteTransition(label = "about")
    val float by loop.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(3000, easing = LinearEasing)),
        label = "float",
    )
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Navy)
            .padding(24.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .size(76.dp)
                    .graphicsLayer { translationY = (kotlin.math.sin(float) * 6).dp.toPx() }
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Flight,
                    contentDescription = null,
                    tint = LightPalette.navy,
                    modifier = Modifier
                        .size(38.dp)
                        .graphicsLayer { rotationZ = 45f + kotlin.math.sin(float) * 6f },
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = Color.White)) { append("BD") }
                    withStyle(SpanStyle(color = RedOnNavy)) { append("2") }
                    withStyle(SpanStyle(color = Color.White)) { append("Germany") }
                },
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp),
            )
            Text("Your path from Bangladesh to German universities", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(16.dp))
            Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.12f)) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = Color.White.copy(alpha = 0.7f))) { append("Made by ") }
                        withStyle(SpanStyle(color = Color.White)) { append("Fhamid") }
                    },
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun Appear(index: Int, content: @Composable () -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(90L * index)
        a.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow))
    }
    Box(
        Modifier.graphicsLayer {
            alpha = a.value.coerceIn(0f, 1f)
            translationY = (1f - a.value) * 30.dp.toPx()
        },
    ) { content() }
}

@Composable
private fun Section(icon: ImageVector, tint: Color, title: String, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, Outline), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(tint.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp)) }
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun Body(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun Bullet(text: String) {
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .padding(top = 7.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(Primary),
        )
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun LinkRow(text: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = Primary, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = Primary)
    }
}
