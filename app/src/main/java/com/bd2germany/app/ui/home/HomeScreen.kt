package com.bd2germany.app.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Euro
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.ui.theme.Accent
import com.bd2germany.app.ui.theme.InkMuted
import com.bd2germany.app.ui.theme.MutedOnNavy
import com.bd2germany.app.ui.theme.Navy
import com.bd2germany.app.ui.theme.Outline
import com.bd2germany.app.ui.theme.Primary
import com.bd2germany.app.ui.theme.PrimarySoft
import kotlinx.coroutines.delay

private data class Feature(val title: String, val subtitle: String, val icon: ImageVector, val route: String)

private val features = listOf(
    Feature("Find programmes", "Every subject, both intakes", Icons.Outlined.Search, "programs"),
    Feature("Programme finder", "See which programmes fit your grades", Icons.Outlined.TravelExplore, "finder"),
    Feature("Study assistant", "Ask in English or Bangla", Icons.Outlined.QuestionAnswer, "assistant"),
    Feature("Deadline tracker", "Countdown and reminders", Icons.Outlined.CalendarMonth, "deadlines"),
    Feature("Universities", "All 300+ German universities", Icons.Outlined.AccountBalance, "universities"),
    Feature("Germany map", "Cities, unis & places near you", Icons.Outlined.Map, "map"),
    Feature("My applications", "Favourites & your progress", Icons.Outlined.FactCheck, "applications"),
    Feature("VPD calculator", "Convert your CGPA to the German grade", Icons.Outlined.Calculate, "vpd"),
    Feature("ECTS matcher", "Check your credits", Icons.AutoMirrored.Outlined.CompareArrows, "ects"),
    Feature("Admission chances", "Estimate your offer chances", Icons.AutoMirrored.Outlined.TrendingUp, "chances"),
    Feature("Cost calculator", "Your budget in taka & euros", Icons.Outlined.Euro, "costs"),
    Feature("Step-by-step guides", "Documents, uni-assist, visa", Icons.AutoMirrored.Outlined.MenuBook, "guides"),
    Feature("German for daily life", "Phrases with Bangla & audio", Icons.Outlined.Forum, "phrases"),
    Feature("Live translator", "German → English & Bangla", Icons.Outlined.Translate, "translator"),
    Feature("About", "Who made this & sources", Icons.Outlined.Info, "about"),
)

/** Home: welcome header plus a tile for each feature. */
@Composable
fun HomeScreen(onOpen: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as BD2GermanyApplication
    val user by app.authRepository.currentUser.collectAsState(initial = null)

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Navy)
                .statusBarsPadding()
                .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                val name = user?.takeIf { !it.isGuest }?.name?.substringBefore(' ')
                Text(if (name == null) "Hallo!" else "Hallo, $name!", color = Color.White, style = MaterialTheme.typography.headlineMedium)
                Text("What do you want to do today?", color = MutedOnNavy, style = MaterialTheme.typography.bodyMedium)
            }
            IconButton(onClick = { onOpen("account") }) {
                Icon(Icons.Outlined.AccountCircle, contentDescription = "Your account", tint = Color.White, modifier = Modifier.size(28.dp))
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.navigationBarsPadding(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(PrimarySoft).height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(4.dp).fillMaxHeight().background(Accent))
                    Text(
                        "Many winter-intake master's deadlines fall between January and July. Start your documents early.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            itemsIndexed(features) { index, feature ->
                FeatureTile(feature, index) { onOpen(feature.route) }
            }
        }
    }
}

@Composable
private fun FeatureTile(feature: Feature, index: Int, onClick: () -> Unit) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(80L * index)
        appear.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow))
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, Outline),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 132.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .graphicsLayer {
                alpha = appear.value.coerceIn(0f, 1f)
                translationY = (1f - appear.value) * 40.dp.toPx()
            },
    ) {
        Column(Modifier.padding(16.dp)) {
            Icon(feature.icon, contentDescription = null, tint = Primary, modifier = Modifier.size(30.dp))
            Spacer(Modifier.height(20.dp))
            Text(feature.title, style = MaterialTheme.typography.titleMedium)
            Text(feature.subtitle, style = MaterialTheme.typography.labelMedium, color = InkMuted)
        }
    }
}
