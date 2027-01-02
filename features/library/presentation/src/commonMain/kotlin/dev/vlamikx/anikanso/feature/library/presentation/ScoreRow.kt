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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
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
        modifier.padding(start = RowStartPadding, end = EndPadding),
        Arrangement.spacedBy(AniKansoTheme.spacing.small),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RowIcon(AppIcons.OwnScore, name, Modifier.width(IconColumn))
            Box(Modifier.weight(1f).testTag(TestTags.EDIT_SCORE)) { ScoreControl(state.format, picks, name, onPick) }
            // Its place stays, so a slider keeps its length.
            Swapping(picks.shown != null, Modifier.size(ClearSize), contentKey = { it.toString() }) { scored ->
                if (scored) {
                    ClearButton(stringResource(Res.string.clear_score), onClick = { picks.pick(0) { onPick(null) } })
                }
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

private val EndPadding = 12.dp
private val ClearSize = 48.dp
