// Plug-and-play Rolling Lottery enrollment toggle component for campsite and lottery setup (UI Component pattern).
// implements Bonus Rolling Lottery
// Outstanding issues: None
// OWNER: Chitkarsh (chitkarshrathi) — Waitlist & Booking
// edited by chitkarsh rathi for rolling lottery feature for wow factor
package com.example.trails.ui.waitlist

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.trails.data.model.MAX_ROLLING_CUTOFF_DAYS
import com.example.trails.data.model.formatRollingDate
import com.example.trails.ui.theme.Forest
import com.example.trails.ui.theme.Mist
import com.example.trails.ui.theme.Moss
import com.example.trails.ui.theme.NightSurface
import com.example.trails.ui.theme.TrailGreen
import com.example.trails.ui.theme.TrailsTheme

/**
 * Constants and tags for the Rolling Lottery feature.
 */
object RollingLotteryConstants {
    const val TAG = "Rolling Lottery"
    const val CARD_TAG = "rolling_lottery_card"
    const val SWITCH_TAG = "rolling_lottery_switch"
    const val BADGE_TAG = "rolling_lottery_badge"
}

/**
 * Whether a campsite is enrolled in the Rolling Lottery, i.e. its tags include [RollingLotteryConstants.TAG].
 * Only enrolled campsites auto-refill a declined win; others just mark the entry DECLINED.
 *
 * @param tags the campsite's tags; null is treated as no tags.
 * @return true if the Rolling Lottery tag is present (case-insensitive).
 */
fun isRollingLottery(tags: List<String>?): Boolean =
    tags.orEmpty().any { it.equals(RollingLotteryConstants.TAG, ignoreCase = true) }

/**
 * Plug-and-play toggle component allowing campsite owners and lottery organizers
 * to enroll listings into the Rolling Lottery system.
 *
 * NOTE FOR TEAMMATES:
 * - Ibrahim (CampsiteFormScreen): You can embed this toggle directly inside your form (e.g. right below TagsSection)
 *   with one line, seamlessly binding to your existing `f.tags` without modifying data models:
 *   ```kotlin
 *   RollingLotteryEnrollmentToggle(
 *       tags = f.tags,
 *       onTagsChange = { updatedTags -> onFieldsChange(f.copy(tags = updatedTags)) }
 *   )
 *   ```
 * - Skanda (LotteryFormScreen): You can embed this toggle in lottery creation wizards to toggle rolling lottery
 *   behavior:
 *   ```kotlin
 *   RollingLotteryEnrollmentToggle(
 *       enrolled = isRollingLottery,
 *       onEnrolledChange = { isRollingLottery = it }
 *   )
 *   ```
 *
 * @param tags list of tags currently attached to the campsite form.
 * @param onTagsChange callback triggered when the toggle is flipped, passing updated tags with "Rolling Lottery" added or removed.
 * @param modifier optional layout modifier.
 */
@Composable
fun RollingLotteryEnrollmentToggle(
    tags: List<String>,
    onTagsChange: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val isEnrolled = tags.any { it.equals(RollingLotteryConstants.TAG, ignoreCase = true) }
    RollingLotteryEnrollmentToggle(
        enrolled = isEnrolled,
        onEnrolledChange = { enabled ->
            val updated = if (enabled) {
                if (!isEnrolled) tags + RollingLotteryConstants.TAG else tags
            } else {
                tags.filterNot { it.equals(RollingLotteryConstants.TAG, ignoreCase = true) }
            }
            onTagsChange(updated)
        },
        modifier = modifier
    )
}

/**
 * Direct boolean-backed Rolling Lottery enrollment switch with title, descriptive subtext, and active status indicator.
 *
 * @param enrolled whether the listing or lottery is currently enrolled in rolling lotteries.
 * @param onEnrolledChange callback invoked when the owner flips the switch.
 * @param modifier optional layout modifier.
 */
@Composable
fun RollingLotteryEnrollmentToggle(
    enrolled: Boolean,
    onEnrolledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    cutoffDaysBeforeBooking: Int? = null,
    onCutoffDaysChange: ((Int) -> Unit)? = null,
    bookingStartMillis: Long? = null
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Forest,
        border = BorderStroke(
            1.dp,
            if (enrolled) TrailGreen.copy(alpha = 0.5f) else Moss
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag(RollingLotteryConstants.CARD_TAG)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Rolling Lottery Auto-Refill",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        if (enrolled) {
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(TrailGreen.copy(alpha = 0.2f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "ACTIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TrailGreen,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Automatically offers declined or expired spots to waitlisted campers within 24 hours until your cutoff date.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Mist
                    )
                }
                Switch(
                    checked = enrolled,
                    onCheckedChange = onEnrolledChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = TrailGreen,
                        uncheckedThumbColor = Mist,
                        uncheckedTrackColor = NightSurface
                    ),
                    modifier = Modifier.testTag(RollingLotteryConstants.SWITCH_TAG)
                )
            }

            // rolling lottery feature: owner cutoff days before booking stepper when rolling lottery is active
            if (enrolled && cutoffDaysBeforeBooking != null && onCutoffDaysChange != null) {
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = Moss.copy(alpha = 0.6f))
                Spacer(Modifier.height(10.dp))
                val days = cutoffDaysBeforeBooking.coerceIn(0, MAX_ROLLING_CUTOFF_DAYS)
                val cutoffDateLabel = bookingStartMillis?.let {
                    formatRollingDate(it - days.toLong() * 24L * 60L * 60L * 1000L)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Keep rolling until",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Text(
                            text = buildString {
                                append("$days day${if (days == 1) "" else "s"} before booking")
                                if (cutoffDateLabel != null) append(" · Ends $cutoffDateLabel")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TrailGreen
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onCutoffDaysChange((days - 1).coerceAtLeast(0)) },
                            enabled = days > 0,
                            modifier = Modifier.size(34.dp).testTag("rolling_cutoff_decrease"),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                            border = BorderStroke(1.dp, Moss)
                        ) {
                            Text("−", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "${days}d",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 4.dp).testTag("rolling_cutoff_value")
                        )
                        OutlinedButton(
                            onClick = { onCutoffDaysChange((days + 1).coerceAtMost(MAX_ROLLING_CUTOFF_DAYS)) },
                            enabled = days < MAX_ROLLING_CUTOFF_DAYS,
                            modifier = Modifier.size(34.dp).testTag("rolling_cutoff_increase"),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                            border = BorderStroke(1.dp, TrailGreen.copy(alpha = 0.6f))
                        ) {
                            Text("+", color = TrailGreen, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// rolling lottery feature: entrant indicator badge displaying rolling cutoff date when available
/**
 * Entrant-facing indicator badge confirming that a campsite or lottery has active Rolling Lottery re-draws.
 *
 * @param modifier optional layout modifier.
 * @param cutoffDateText optional formatted date indicating how long rolling refills remain active.
 */
@Composable
fun RollingLotteryBadge(
    modifier: Modifier = Modifier,
    cutoffDateText: String? = null
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(NightSurface)
            .border(1.dp, TrailGreen.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag(RollingLotteryConstants.BADGE_TAG)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🎲 ", fontSize = 12.sp)
            Text(
                text = if (!cutoffDateText.isNullOrBlank()) {
                    "Rolling Lottery · Draws run until $cutoffDateText"
                } else {
                    "Rolling Lottery Auto-Refill Enabled"
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = TrailGreen
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0F0C)
@Composable
private fun RollingLotteryEnrollmentTogglePreview() {
    TrailsTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            RollingLotteryEnrollmentToggle(enrolled = true, onEnrolledChange = {})
            Spacer(Modifier.height(12.dp))
            RollingLotteryEnrollmentToggle(enrolled = false, onEnrolledChange = {})
            Spacer(Modifier.height(12.dp))
            RollingLotteryBadge()
        }
    }
}
