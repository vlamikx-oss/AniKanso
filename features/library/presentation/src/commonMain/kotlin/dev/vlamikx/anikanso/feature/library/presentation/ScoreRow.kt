// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.component.Hint
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.Swapping
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.clear_score
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.score
import org.jetbrains.compose.resources.stringResource

/**
 * The entry's score as the control of the Viewer's Score format, and under it one for each section of a Viewer with
 * advanced scoring. [onPick] gets null when the score is cleared, and [onPickSection] a section's name and score.
 */
@Composable
internal fun ScoreRow(
    state: ScoreState,
    onPick: (Double?) -> Unit,
    onPickSection: (String, Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = stringResource(Res.string.score)
    val picks = rememberScorePicks(state.format, state.shown)
    Column(
        modifier.padding(start = StartPadding, end = EndPadding),
        Arrangement.spacedBy(AniKansoTheme.spacing.small),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Hint(name, Modifier.width(IconColumn)) {
                Icon(
                    painter = AppIcons.OwnScore.painter(filled = true),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box(Modifier.weight(1f)) { ScoreControl(state.format, picks, name, onPick) }
            // Its place stays, so a slider keeps its length.
            Swapping(picks.shown != null, Modifier.size(ClearSize), contentKey = { it.toString() }) { scored ->
                if (scored) ClearButton(onClick = { picks.pick(0) { onPick(null) } })
            }
        }
        for (section in state.sections) {
            key(section.name) {
                // The name is above a slider, and beside anything shorter.
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(start = IconColumn, end = ClearSize),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(section.name, style = MaterialTheme.typography.bodyLarge)
                    ScoreControl(
                        format = state.format,
                        picks = rememberScorePicks(state.format, section.value.takeIf { it > 0 }),
                        name = section.name,
                        onPick = { onPickSection(section.name, it) },
                        brief = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun ClearButton(onClick: () -> Unit) {
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    ControlHint(stringResource(Res.string.clear_score)) { label ->
        IconButton(
            onClick = {
                // The button goes away with the score. The keyboard goes on from the control before it.
                if (focused) focus.moveFocus(FocusDirection.Previous)
                onClick()
            },
            modifier = label.onFocusChanged { focused = it.isFocused }.pointerHoverIcon(PointerIcon.Hand),
        ) {
            Icon(AppIcons.Clear.painter(), contentDescription = null)
        }
    }
}

private val StartPadding = 20.dp
private val EndPadding = 12.dp

/** The icons of the sheet's rows, and the gap after them. */
private val IconColumn = 40.dp
private val ClearSize = 48.dp
