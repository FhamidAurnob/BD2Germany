package com.bd2germany.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.bd2germany.app.ui.theme.InkMuted
import com.bd2germany.app.ui.web.LocalOpenWeb

/** DAAD's official database of international programmes. Must be named and linked wherever its data is shown. */
const val DAAD_PROGRAMMES_URL = "https://www.daad.de/international-programmes"

@Composable
fun DaadLinkCard(modifier: Modifier = Modifier) {
    val openWeb = LocalOpenWeb.current
    val blue = Color(0xFF1D4ED8)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = blue.copy(alpha = 0.07f),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable { openWeb(DAAD_PROGRAMMES_URL, "DAAD programmes") },
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(blue.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.TravelExplore, contentDescription = null, tint = blue) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Search 2,000+ programs on DAAD", style = MaterialTheme.typography.titleMedium, color = blue)
                Text(
                    "The official German database of English-taught degrees. Opens right here in the app.",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkMuted,
                )
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = blue)
        }
    }
}

/** The credit DAAD asks for wherever programmes from its database are shown. */
@Composable
fun DaadCredit(modifier: Modifier = Modifier) {
    val openWeb = LocalOpenWeb.current
    Text(
        "Source: DAAD International Programmes",
        style = MaterialTheme.typography.labelMedium,
        color = Color(0xFF1D4ED8),
        modifier = modifier
            .clickable { openWeb(DAAD_PROGRAMMES_URL, "DAAD programmes") }
            .padding(vertical = 8.dp),
    )
}
