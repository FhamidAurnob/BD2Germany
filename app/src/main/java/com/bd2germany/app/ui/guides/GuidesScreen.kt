package com.bd2germany.app.ui.guides

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChecklistRtl
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.data.guides.Guide
import com.bd2germany.app.data.guides.GuideContent
import com.bd2germany.app.data.guides.PRONUNCIATION_GUIDE_ID
import com.bd2germany.app.ui.components.ScreenScaffold
import com.bd2germany.app.ui.components.TtsFixButtons
import com.bd2germany.app.ui.theme.BdGreen
import com.bd2germany.app.ui.theme.BdRed
import com.bd2germany.app.ui.theme.DeGold
import com.bd2germany.app.ui.theme.InkMuted
import com.bd2germany.app.ui.theme.Outline
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val guideColors = listOf(BdGreen, Color(0xFF6366F1), Color(0xFF0EA5E9), Color(0xFFF59E0B), BdRed, Color(0xFF14B8A6), Color(0xFFEC4899))

private fun iconFor(key: String): ImageVector = when (key) {
    "map" -> Icons.Outlined.Map
    "school" -> Icons.Outlined.School
    "graduation" -> Icons.Outlined.WorkspacePremium
    "checklist" -> Icons.Outlined.ChecklistRtl
    "assignment" -> Icons.AutoMirrored.Outlined.Assignment
    "translate" -> Icons.Outlined.Translate
    "money" -> Icons.Outlined.Payments
    "flight" -> Icons.Outlined.Flight
    "voice" -> Icons.Outlined.RecordVoiceOver
    "transport" -> Icons.Outlined.DirectionsBus
    else -> Icons.Outlined.Home
}

@Composable
fun GuidesScreen(onBack: () -> Unit, onOpenGuide: (String) -> Unit) {
    ScreenScaffold(title = "Step-by-step guides", subtitle = "Everything from shortlist to arrival", onBack = onBack) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
        ) {
            itemsIndexed(GuideContent.guides, key = { _, g -> g.id }) { i, guide ->
                GuideCard(guide, guideColors[i % guideColors.size], i) { onOpenGuide(guide.id) }
            }
        }
    }
}

@Composable
private fun GuideCard(guide: Guide, color: Color, index: Int, onClick: () -> Unit) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(50L * index)
        appear.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow))
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = appear.value.coerceIn(0f, 1f)
                translationX = (1f - appear.value) * 40.dp.toPx()
            }
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(color.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) { Icon(iconFor(guide.iconKey), contentDescription = null, tint = color) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(guide.title, style = MaterialTheme.typography.titleMedium)
                Text(guide.subtitle, style = MaterialTheme.typography.bodyMedium, color = InkMuted)
            }
            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = InkMuted)
        }
    }
}

@Composable
fun GuideDetailScreen(guideId: String, onBack: () -> Unit) {
    val guide = GuideContent.byId(guideId)
    val context = LocalContext.current
    val checklistRepo = (context.applicationContext as BD2GermanyApplication).checklistRepository
    val done by checklistRepo.done.collectAsState(initial = emptySet())
    val scope = rememberCoroutineScope()

    ScreenScaffold(
        title = guide?.title ?: "Guide",
        subtitle = guide?.let {
            if (it.checklist.isNotEmpty()) "${it.checklist.count { c -> c.id in done }} of ${it.checklist.size} ready" else it.subtitle
        },
        onBack = onBack,
    ) {
        if (guide == null) return@ScreenScaffold
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
        ) {
            if (guide.checklist.isNotEmpty()) {
                item {
                    val progress by animateFloatAsState(
                        guide.checklist.count { it.id in done }.toFloat() / guide.checklist.size,
                        tween(500),
                        label = "checklist",
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(Outline),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(progress)
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(BdGreen),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }
                itemsIndexed(guide.checklist, key = { _, c -> c.id }) { _, item ->
                    ChecklistRow(item.text, item.id in done) { scope.launch { checklistRepo.toggle(item.id) } }
                }
            }
            itemsIndexed(guide.steps) { i, step ->
                TimelineStep(number = i + 1, title = step.title, body = step.body, isLast = i == guide.steps.lastIndex)
            }
            if (guide.id == PRONUNCIATION_GUIDE_ID) {
                item {
                    Spacer(Modifier.height(4.dp))
                    TtsFixButtons()
                }
            }
            guide.source?.let { url ->
                item {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, tint = BdGreen, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Official source", color = BdGreen)
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineStep(number: Int, title: String, body: String, isLast: Boolean) {
    Row(Modifier.height(IntrinsicSize.Min)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(36.dp)) {
            Box(
                Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(BdGreen),
                contentAlignment = Alignment.Center,
            ) { Text("$number", color = Color.White, style = MaterialTheme.typography.labelLarge) }
            if (!isLast) {
                Box(
                    Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(BdGreen.copy(alpha = 0.25f)),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 14.dp),
        ) {
            Column(Modifier.padding(14.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(body, style = MaterialTheme.typography.bodyMedium, color = InkMuted)
            }
        }
    }
}

@Composable
private fun ChecklistRow(text: String, checked: Boolean, onToggle: () -> Unit) {
    val box by animateColorAsState(if (checked) BdGreen else Color.Transparent, label = "check-bg")
    val border by animateColorAsState(if (checked) BdGreen else Outline, label = "check-border")
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onToggle),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(border)
                    .padding(2.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (checked) box else MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center,
            ) {
                if (checked) Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                color = if (checked) InkMuted else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (checked) TextDecoration.LineThrough else null,
            )
        }
    }
}
