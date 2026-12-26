package com.bd2germany.app.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Euro
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.ui.theme.BdGreen
import com.bd2germany.app.ui.theme.BdRed
import com.bd2germany.app.ui.theme.Brand
import com.bd2germany.app.ui.theme.DeGold
import com.bd2germany.app.ui.theme.InkMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class Feature(val title: String, val subtitle: String, val icon: ImageVector, val tint: Color, val route: String)

private val features = listOf(
    Feature("Find programs", "Every subject, both intakes", Icons.Outlined.Search, BdGreen, "programs"),
    Feature("Programme finder", "See which programmes fit your grades", Icons.Outlined.TravelExplore, Color(0xFF1D4ED8), "finder"),
    Feature("Deadline tracker", "Countdown and reminders", Icons.Outlined.CalendarMonth, BdRed, "deadlines"),
    Feature("Universities", "All 300+ German universities", Icons.Outlined.AccountBalance, Color(0xFF8B5CF6), "universities"),
    Feature("Germany map", "Cities, unis & places near you", Icons.Outlined.Map, Color(0xFF0D9488), "map"),
    Feature("My applications", "Favourites & your progress", Icons.Outlined.FactCheck, Color(0xFFEC4899), "applications"),
    Feature("VPD calculator", "Convert your CGPA to the German grade", Icons.Outlined.Calculate, Color(0xFF6366F1), "vpd"),
    Feature("ECTS matcher", "Check your credits", Icons.AutoMirrored.Outlined.CompareArrows, Color(0xFF0EA5E9), "ects"),
    Feature("Admission chances", "Estimate your offer chances", Icons.AutoMirrored.Outlined.TrendingUp, Color(0xFFF59E0B), "chances"),
    Feature("Cost calculator", "Your budget in taka & euros", Icons.Outlined.Euro, Color(0xFF0F766E), "costs"),
    Feature("Step-by-step guides", "Documents, uni-assist, visa", Icons.AutoMirrored.Outlined.MenuBook, BdRed, "guides"),
    Feature("German for daily life", "Phrases with Bangla & audio", Icons.Outlined.Forum, Color(0xFF22C55E), "phrases"),
    Feature("Live translator", "German → English & Bangla", Icons.Outlined.Translate, Color(0xFF14B8A6), "translator"),
    Feature("About", "Who made this & sources", Icons.Outlined.Info, Color(0xFF64748B), "about"),
)

/** Home: welcome header plus a tile for each feature. */
@Composable
fun HomeScreen(onLoggedOut: () -> Unit, onOpen: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as BD2GermanyApplication
    val user by app.authRepository.currentUser.collectAsState(initial = null)
    val scope = rememberCoroutineScope()

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Box(
                Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(Brand.header)
                    .padding(20.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (user?.isGuest == true || user == null) "Hallo! 👋" else "Hallo, ${user?.name?.substringBefore(' ')} 👋", color = Color.White, style = MaterialTheme.typography.headlineMedium)
                            Text("What do you want to do today?", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodyMedium)
                        }
                        IconButton(onClick = {
                            scope.launch {
                                app.authRepository.logout()
                                onLoggedOut()
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = "Log out", tint = Color.White)
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Surface(shape = RoundedCornerShape(18.dp), color = Color.White.copy(alpha = 0.12f)) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(DeGold))
                            Spacer(Modifier.size(10.dp))
                            Text(
                                "Tip: many winter-intake master's deadlines fall between January and July. Start your documents early.",
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }

        itemsIndexed(features) { index, feature ->
            FeatureTile(feature, index) { onOpen(feature.route) }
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
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .graphicsLayer {
                alpha = appear.value.coerceIn(0f, 1f)
                translationY = (1f - appear.value) * 40.dp.toPx()
            },
    ) {
        Column(Modifier.padding(16.dp)) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(feature.tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(feature.icon, contentDescription = null, tint = feature.tint)
            }
            Spacer(Modifier.weight(1f))
            Text(feature.title, style = MaterialTheme.typography.titleMedium)
            Text(feature.subtitle, style = MaterialTheme.typography.labelMedium, color = InkMuted)
        }
    }
}
