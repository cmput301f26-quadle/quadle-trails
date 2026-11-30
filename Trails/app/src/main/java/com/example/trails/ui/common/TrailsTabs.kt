// The segmented tabs at the top of the camper and owner homes.
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help move Hosting's tabs here so campers get the same control.
package com.example.trails.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * One segment of [TrailsTabs].
 *
 * @property label the text on the segment.
 * @property testTag tag for UI tests.
 * @property badge a count to draw attention to; 0 shows none.
 * @property badgeDescription what a screen reader says for the badge.
 */
data class TrailsTab(
    val label: String,
    val testTag: String,
    val badge: Int = 0,
    val badgeDescription: String = ""
)

/**
 * Segmented pill toggle.
 *
 * @param tabs the segments, left to right.
 * @param selected index of the segment that is showing.
 * @param onSelect called with the index tapped.
 * @param modifier modifier for the control.
 */
@Composable
fun TrailsTabs(tabs: List<TrailsTab>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val outer = RoundedCornerShape(14.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(outer)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, outer)
            .padding(5.dp)
            .selectableGroup()
    ) {
        tabs.forEachIndexed { index, tab ->
            val isSelected = index == selected
            Row(
                Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .selectable(isSelected, role = Role.Tab, onClick = { onSelect(index) })
                    .padding(horizontal = 4.dp)
                    .testTag(tab.testTag),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    tab.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (tab.badge > 0) {
                    Badge(
                        containerColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        contentColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.semantics { contentDescription = tab.badgeDescription }
                    ) { Text(tab.badge.toString()) }
                }
            }
        }
    }
}
