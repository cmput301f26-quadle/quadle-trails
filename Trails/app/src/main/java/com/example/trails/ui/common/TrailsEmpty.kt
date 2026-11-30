// The shared "nothing here" and "something went wrong" layout, hosted by a crew character.
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help build the layout.
package com.example.trails.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * A character, a title, an optional line and an optional button. Centre it in the space
 * it should fill.
 *
 * @param image the character; the brand kit says which belongs to each area. Null on
 *  serious screens, where a character would be out of place.
 * @param title what is (not) here.
 * @param modifier modifier for the column.
 * @param body a muted line under [title].
 * @param titleTag test tag for [title].
 * @param action the button's text, or null for no button.
 * @param actionTag test tag for the button.
 * @param onAction called from the button.
 */
@Composable
fun TrailsEmpty(
    @DrawableRes image: Int?,
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    titleTag: String = "",
    action: String? = null,
    actionTag: String = "",
    onAction: () -> Unit = {}
) {
    Column(
        modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (image != null) {
            Image(painterResource(image), contentDescription = null, modifier = Modifier.size(width = 96.dp, height = 112.dp))
        }
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag(titleTag)
        )
        if (body != null) {
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        if (action != null) {
            Spacer(Modifier.height(4.dp))
            Button(onClick = onAction, modifier = Modifier.testTag(actionTag)) { Text(action) }
        }
    }
}
