// OWNER: Neaz (NeazMZ06) — Search & Discovery
// edited by chitkarsh rathi for campmatch feature for wow factor
// USER STORIES: 01.01.04
// PURPOSE: Reusable campsite summary card for entrants.
// Outstanding issues: none.
package com.example.trails.ui.discovery

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.trails.R
import com.example.trails.data.fake.TestCampsites
import com.example.trails.data.model.Campsite
import com.example.trails.matcher.ui.MatchScoreBadge
import com.example.trails.ui.campsite.CampsiteFormFields
import com.example.trails.ui.campsite.formatRating
import com.example.trails.ui.common.CampsiteImage
import com.example.trails.ui.lottery.formatDateTime
import com.example.trails.ui.profile.AdminAmber
import com.example.trails.ui.theme.TrailsTheme
import com.google.firebase.Timestamp

/**
 * Summary of one campsite: photo, name, location, capacity, price, rating, and amenities.
 *
 * @param campsite the site to show.
 * @param onClick called when the card is tapped.
 * @param modifier applied to the card.
 * @param matchScore optional CampMatch compatibility score (0-100) shown when preferences are set.
 * @param registration whether its lottery can be joined; hidden when null.
 */
@Composable
fun CampsiteSummaryCard(
    campsite: Campsite,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    matchScore: Int? = null,
    registration: CampRegistration? = null
) {
    OutlinedCard(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        modifier = modifier
            .fillMaxWidth()
            .testTag(CampsiteSummaryCardTags.card(campsite.id))
    ) {
        Column {
            Banner(campsite)
            Column(Modifier.padding(12.dp)) {
                // campmatch feature: display dynamic CampMatch score badge alongside campsite title when configured
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        campsite.name,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (matchScore != null) {
                        MatchScoreBadge(score = matchScore)
                    }
                }
                if (registration != null) RegistrationLine(registration)
                Text(
                    stringResource(
                        R.string.discovery_card_location_guests,
                        campsite.locationName,
                        campsite.maxOccupancy
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(
                        R.string.discovery_card_price,
                        CampsiteFormFields.formatPrice(campsite.pricePerNight)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(8.dp))
                if (campsite.ratingCount > 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            stringResource(R.string.discovery_card_rating, formatRating(campsite.ratingAverage)),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            pluralStringResource(
                                R.plurals.discovery_rating_count,
                                campsite.ratingCount,
                                campsite.ratingCount
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        stringResource(R.string.discovery_card_no_rating),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (campsite.tags.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        campsite.tags.take(3).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.discovery_lottery_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Wide promo photo, or a scene when the campsite has none.
 *
 * @param campsite whose photo to show.
 */
@Composable
private fun Banner(campsite: Campsite) {
    CampsiteImage(
        campsite.imageUrl,
        contentDescription = stringResource(R.string.discovery_photo_desc),
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp),
        bannerFor = campsite.id
    )
}

/** "Registration open · closes Jun 1, 09:00", with a dot; the words carry the meaning, not the color. */
@Composable
private fun RegistrationLine(registration: CampRegistration) {
    fun date(time: Timestamp?) = time?.let { formatDateTime(it.toDate().time) }
    val (text, color) = when (registration.status) {
        CampRegistration.Status.OPEN ->
            (date(registration.closes)?.let { stringResource(R.string.discovery_registration_open, it) }
                ?: stringResource(R.string.discovery_registration_open_no_date)) to MaterialTheme.colorScheme.primary
        CampRegistration.Status.NOT_OPEN ->
            (date(registration.opens)?.let { stringResource(R.string.discovery_registration_soon, it) }
                ?: stringResource(R.string.discovery_registration_soon_no_date)) to AdminAmber
        CampRegistration.Status.CLOSED ->
            (date(registration.closes)?.let { stringResource(R.string.discovery_registration_closed, it) }
                ?: stringResource(R.string.discovery_registration_closed_no_date)) to MaterialTheme.colorScheme.error
        CampRegistration.Status.NONE ->
            stringResource(R.string.discovery_registration_none) to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        Modifier.padding(vertical = 4.dp).testTag(CampsiteSummaryCardTags.REGISTRATION),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Text(text, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

/** Test tags for the summary card. */
object CampsiteSummaryCardTags {
    const val REGISTRATION = "discovery_card_registration"

    /**
     * Tag for one campsite card.
     *
     * @param id the campsite id.
     * @return a tag unique to that card.
     */
    fun card(id: String) = "discovery_card_$id"
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun CampsiteSummaryCardRatedPreview() {
    TrailsTheme {
        CampsiteSummaryCard(
            campsite = TestCampsites.all.first { it.id == TestCampsites.BANFF_ID },
            onClick = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun CampsiteSummaryCardUnratedPreview() {
    TrailsTheme {
        CampsiteSummaryCard(
            campsite = TestCampsites.all.first { it.id == TestCampsites.HINTON_ID },
            onClick = {}
        )
    }
}
