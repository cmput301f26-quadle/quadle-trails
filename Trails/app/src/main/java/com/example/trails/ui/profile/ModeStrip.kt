// Makes the current mode obvious: the strip on every owner and admin screen, and the prompt that
// asks before doing something as a camper (US 03.11.01).
// OWNER: Aarav (aarav-kapoor-cs) — Identity, Profile & Roles
// Outstanding issues: None currently known.
// AI assistance: Used AI to help build the mode strip and the camper prompt.
package com.example.trails.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.trails.R
import com.example.trails.data.fake.CurrentUser
import com.example.trails.data.model.Role
import com.example.trails.ui.navigation.goToHomeFor
import com.example.trails.ui.theme.TrailsTheme

/**
 * The strip under the status bar on every owner and admin screen; campers see none. It is
 * always in the layout, so a switch made from it finishes even after it disappears.
 *
 * @param mode the current mode.
 * @param navController used to go to the new mode's home.
 */
@Composable
fun ModeStrip(mode: Role, navController: NavController) {
    val viewModel: ProfileViewModel = viewModel(key = "mode-strip-${CurrentUser.id()}") { ProfileViewModel() }
    ModeSwitchHost(navController, viewModel) { _, open ->
        if (mode != Role.ENTRANT) ModeStripContent(mode, onSwitch = open)
    }
}

/**
 * Stateless mode strip: icon, "Hosting mode" or "Admin mode", and Switch.
 *
 * @param mode owner or admin.
 * @param onSwitch called from "Switch".
 */
@Composable
fun ModeStripContent(mode: Role, onSwitch: () -> Unit) {
    val color = modeColor(mode)
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .background(color.copy(alpha = 0.18f))
            .statusBarsPadding()
            .heightIn(min = 36.dp)
            .padding(start = 16.dp, end = 4.dp)
            .testTag(ModeStripTags.STRIP),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (mode == Role.ADMIN) Icons.Filled.Shield else Icons.Filled.Key,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            stringResource(if (mode == Role.ADMIN) R.string.mode_strip_admin else R.string.mode_strip_owner),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.weight(1f)
        )
        TextButton(
            onClick = onSwitch,
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier.height(36.dp).testTag(ModeStripTags.SWITCH)
        ) {
            Text(stringResource(R.string.mode_strip_switch), color = color)
        }
    }
}

/**
 * Returns a function that runs an action as a camper. In another mode it first asks to
 * switch, goes to the camper home and then runs the action, so Back from it makes sense.
 *
 * @param navController used to go to the camper home.
 */
@Composable
fun rememberCamperGate(navController: NavController): (() -> Unit) -> Unit {
    val viewModel: ProfileViewModel = viewModel(key = "camper-gate-${CurrentUser.id()}") { ProfileViewModel() }
    val state by viewModel.uiState.collectAsState()
    val modeSwitch by viewModel.modeSwitch.collectAsState()
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }

    LaunchedEffect(modeSwitch) {
        if (modeSwitch !is ModeSwitchState.Switched) return@LaunchedEffect
        val action = pending
        pending = null
        viewModel.onModeSwitchHandled()
        navController.goToHomeFor(Role.ENTRANT)
        action?.invoke()
    }

    val user = (state as? ProfileUiState.Loaded)?.user
    if (pending != null) {
        val cancel = {
            pending = null
            viewModel.onModeSwitchHandled()
        }
        AlertDialog(
            onDismissRequest = cancel,
            title = { Text(stringResource(R.string.camper_gate_title)) },
            text = {
                Text(
                    stringResource(
                        if (modeSwitch is ModeSwitchState.Failed) R.string.camper_gate_error else R.string.camper_gate_body
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.onModeSelected(Role.ENTRANT) },
                    enabled = modeSwitch != ModeSwitchState.Switching,
                    modifier = Modifier.testTag(ModeStripTags.GATE_CONFIRM)
                ) { Text(stringResource(R.string.camper_gate_confirm)) }
            },
            dismissButton = { TextButton(onClick = cancel) { Text(stringResource(R.string.camper_gate_cancel)) } }
        )
    }

    return { action ->
        if (user == null || effectiveMode(user) == Role.ENTRANT || !canSwitchTo(user, Role.ENTRANT)) action()
        else pending = action
    }
}

/** Test tags for the mode strip and the camper prompt. */
object ModeStripTags {
    const val STRIP = "mode_strip"
    const val SWITCH = "mode_strip_switch"
    const val GATE_CONFIRM = "camper_gate_confirm"
}

/** Preview: hosting. */
@Preview
@Composable
private fun ModeStripPreview() {
    TrailsTheme { ModeStripContent(Role.OWNER, onSwitch = {}) }
}
