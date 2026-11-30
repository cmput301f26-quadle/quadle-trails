// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.07.01, 03.01.01, 03.02.01, 03.03.01
// PURPOSE: The "Flag for policy review" button, its result messages and its dialog (rule chips and an
//   optional note), shared by the admin Campsite, Profile and Image pages. No Figma mockup, so it
//   follows the Remove dialog's style.
// Outstanding issues: the rule names are fixed in the app; the App policy cards aren't rule names.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.trails.R
import com.example.trails.ui.theme.TrailsTheme

/** The app rules an admin can choose from, in the order the chips appear. */
internal val flagRules: List<Int> = listOf(
    R.string.admin_flag_rule_accurate,
    R.string.admin_flag_rule_respectful,
    R.string.admin_flag_rule_bookings,
    R.string.admin_flag_rule_safety,
    R.string.admin_flag_rule_other
)

/**
 * The outlined "Flag for policy review" button with the last result above it, and the dialog while
 * it's open.
 *
 * @param state where the flag flow is.
 * @param enabled false to grey the button out, e.g. while a removal is running.
 * @param onClick called when the button is tapped.
 * @param onConfirm called with the chosen rule and the note when Flag is tapped in the dialog.
 * @param onDismiss called when Cancel is tapped or the dialog is dismissed.
 */
@Composable
internal fun AdminFlagSection(
    state: FlagState,
    enabled: Boolean = true,
    onClick: () -> Unit,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    when (state) {
        FlagState.Done -> ResultText(stringResource(R.string.admin_flag_done), AdminFlagTags.DONE)
        FlagState.AlreadyFlagged -> ResultText(stringResource(R.string.admin_flag_already), AdminFlagTags.ALREADY)
        else -> Unit
    }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && state != FlagState.Saving,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ReportAmber),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .testTag(AdminFlagTags.FLAG_BUTTON)
    ) {
        Text(stringResource(R.string.admin_flag_button), color = ReportAmber)
    }
    if (state == FlagState.Choosing || state == FlagState.Saving || state == FlagState.Error) {
        AdminFlagDialog(state, onConfirm = onConfirm, onDismiss = onDismiss)
    }
}

/**
 * Centred message above the flag button.
 *
 * @param text the message.
 * @param tag test tag for the message.
 */
@Composable
private fun ResultText(text: String, tag: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .testTag(tag)
    )
}

/**
 * Dialog with one chip per rule (one must be chosen), an optional note of up to [FLAG_NOTE_MAX]
 * characters, Cancel and Flag. The chosen rule and note are kept here until the dialog closes.
 *
 * @param state [FlagState.Saving] disables everything; [FlagState.Error] shows the error message.
 * @param onConfirm called with the chosen rule and the note when Flag is tapped.
 * @param onDismiss called when Cancel is tapped or the dialog is dismissed; not while saving.
 * @param initialRule the rule chosen when the dialog opens, or null for none; used by previews.
 */
@Composable
internal fun AdminFlagDialog(
    state: FlagState,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit,
    initialRule: String? = null
) {
    var rule by rememberSaveable { mutableStateOf(initialRule) }
    var note by rememberSaveable { mutableStateOf("") }
    val saving = state == FlagState.Saving
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        icon = { Icon(Icons.Outlined.Flag, contentDescription = null, tint = ReportAmber) },
        title = { Text(stringResource(R.string.admin_flag_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.admin_flag_rule_label))
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    flagRules.forEach { id ->
                        val name = stringResource(id)
                        AdminFilterChip(
                            label = name,
                            selected = rule == name,
                            onClick = { rule = name },
                            tag = AdminFlagTags.rule(name),
                            enabled = !saving
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(FLAG_NOTE_MAX) },
                    enabled = !saving,
                    label = { Text(stringResource(R.string.admin_flag_note_label)) },
                    supportingText = { Text(stringResource(R.string.admin_flag_note_counter, note.length, FLAG_NOTE_MAX)) },
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(AdminFlagTags.NOTE)
                )
                if (state == FlagState.Error) {
                    Text(
                        stringResource(R.string.admin_flag_error),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag(AdminFlagTags.ERROR)
                    )
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !saving,
                modifier = Modifier.testTag(AdminFlagTags.CANCEL)
            ) {
                Text(stringResource(R.string.admin_remove_cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = { rule?.let { onConfirm(it, note) } },
                enabled = rule != null && !saving,
                modifier = Modifier.testTag(AdminFlagTags.CONFIRM)
            ) {
                Text(stringResource(R.string.admin_flag_confirm))
            }
        },
        modifier = Modifier.testTag(AdminFlagTags.DIALOG)
    )
}

/**
 * Test tags used by UI tests to find the flag button, its messages and its dialog.
 *
 * @property FLAG_BUTTON the "Flag for policy review" button.
 * @property DIALOG the dialog.
 * @property NOTE the note field.
 * @property CONFIRM the Flag button in the dialog.
 * @property CANCEL the Cancel button in the dialog.
 * @property DONE the "Added to policy review" message.
 * @property ALREADY the "Already in policy review" message.
 * @property ERROR the "Couldn't flag" message in the dialog.
 */
object AdminFlagTags {
    const val FLAG_BUTTON = "admin_flag_button"
    const val DIALOG = "admin_flag_dialog"
    const val NOTE = "admin_flag_note"
    const val CONFIRM = "admin_flag_confirm"
    const val CANCEL = "admin_flag_cancel"
    const val DONE = "admin_flag_done"
    const val ALREADY = "admin_flag_already"
    const val ERROR = "admin_flag_error"

    /**
     * Tag for one rule's chip.
     *
     * @param name the rule's name.
     * @return the chip's test tag.
     */
    fun rule(name: String) = "admin_flag_rule_$name"
}

/** Design-time preview of the dialog just opened, with no rule chosen. */
@Preview(showBackground = true, heightDp = 800)
@Composable
private fun AdminFlagDialogPreview() {
    TrailsTheme { AdminFlagDialog(FlagState.Choosing, onConfirm = { _, _ -> }, onDismiss = {}) }
}

/** Design-time preview of the dialog while the report is being saved. */
@Preview(showBackground = true, heightDp = 800)
@Composable
private fun AdminFlagDialogSavingPreview() {
    TrailsTheme {
        AdminFlagDialog(FlagState.Saving, onConfirm = { _, _ -> }, onDismiss = {}, initialRule = "Safety")
    }
}

/** Design-time preview of the dialog after saving failed. */
@Preview(showBackground = true, heightDp = 800)
@Composable
private fun AdminFlagDialogErrorPreview() {
    TrailsTheme {
        AdminFlagDialog(FlagState.Error, onConfirm = { _, _ -> }, onDismiss = {}, initialRule = "Safety")
    }
}

/** Design-time preview of the button after the report was saved. */
@Preview(showBackground = true)
@Composable
private fun AdminFlagDonePreview() {
    TrailsTheme {
        Column(Modifier.padding(24.dp)) {
            AdminFlagSection(FlagState.Done, onClick = {}, onConfirm = { _, _ -> }, onDismiss = {})
        }
    }
}
