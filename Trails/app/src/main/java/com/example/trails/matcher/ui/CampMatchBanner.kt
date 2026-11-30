// Plug-and-play CampMatch discovery banner and button components for entrants (UI Component).
// implements Bonus CampMatch Recommendation Engine
// Outstanding issues: None
// OWNER: Chitkarsh (chitkarshrathi) — Waitlist & Matching
package com.example.trails.matcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.trails.ui.theme.Forest
import com.example.trails.ui.theme.Mist
import com.example.trails.ui.theme.NightSurface
import com.example.trails.ui.theme.TrailGreen
import com.example.trails.ui.theme.TrailsTheme

/**
 * Plug-and-play CampMatch banner and button components for entrants to discover and launch the CampMatch recommendation screen.
 *
 * NOTE FOR TEAMMATES:
 * - Neaz (BrowseScreen): To offer campers the CampMatch recommendation engine, you can embed either component
 *   with a single line:
 *   ```kotlin
 *   CampMatchBanner(
 *       onClick = { navController.navigate(CampMatchNavigation.CAMP_MATCH_ROUTE) },
 *       modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
 *   )
 *   ```
 *   Or add a compact button in the search/filter header:
 *   ```kotlin
 *   CampMatchButton(
 *       onClick = { navController.navigate(CampMatchNavigation.CAMP_MATCH_ROUTE) }
 *   )
 *   ```
 *
 * @param onClick callback triggered when the entrant taps the banner.
 * @param modifier optional layout modifier.
 */
@Composable
fun CampMatchBanner(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Forest,
        border = androidx.compose.foundation.BorderStroke(1.dp, TrailGreen.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("camp_match_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(NightSurface)
                        .border(1.dp, TrailGreen.copy(alpha = 0.3f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = "CampMatch Star",
                        tint = TrailGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "CampMatch™ Matchmaker",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Rank campsites by amenities, budget & odds",
                        style = MaterialTheme.typography.bodySmall,
                        color = Mist
                    )
                }
            }
            Text(
                text = "Try ›",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = TrailGreen,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

/**
 * Compact CampMatch button with an icon and label.
 *
 * @param onClick callback triggered when tapped.
 * @param modifier optional layout modifier.
 */
@Composable
fun CampMatchButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.testTag("camp_match_button")
    ) {
        Icon(
            imageVector = Icons.Filled.Star,
            contentDescription = null,
            tint = TrailGreen,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "CampMatch",
            fontWeight = FontWeight.SemiBold,
            color = TrailGreen
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0F0C)
@Composable
private fun CampMatchBannerPreview() {
    TrailsTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            CampMatchBanner(onClick = {})
            Spacer(modifier = Modifier.size(12.dp))
            CampMatchButton(onClick = {})
        }
    }
}
