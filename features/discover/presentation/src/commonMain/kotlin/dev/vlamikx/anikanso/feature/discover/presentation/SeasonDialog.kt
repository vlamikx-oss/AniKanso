// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.ChoiceRow
import dev.vlamikx.anikanso.core.designsystem.component.LeftAndRight
import dev.vlamikx.anikanso.core.designsystem.component.ListHeading
import dev.vlamikx.anikanso.core.designsystem.component.YearList
import dev.vlamikx.anikanso.core.designsystem.component.movesFocus
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.feature.discover.domain.OLDEST_SEASON_YEAR
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.cancel
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.filter_season
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.filter_year
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.ok
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.pick_season
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.season_fall
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.season_of_year
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.season_spring
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.season_summer
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.season_winter
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Picks any Season from [OLDEST_SEASON_YEAR] to [newestYear]. It opens on the [shown] one, and [onPick] gets the season
 * and the year together.
 */
// `BasicAlertDialog` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SeasonDialog(shown: Season, newestYear: Int, onPick: (Season) -> Unit, onDismiss: () -> Unit) {
    BasicAlertDialog(onDismissRequest = onDismiss) { SeasonPicker(shown, newestYear, onPick, onDismiss) }
}

/** What the dialog shows, as Material's `AlertDialog` draws it: a preview can't draw a window of its own. */
@Composable
private fun SeasonPicker(shown: Season, newestYear: Int, onPick: (Season) -> Unit, onDismiss: () -> Unit) {
    var season by rememberSaveable { mutableStateOf(shown.season) }
    var year by rememberSaveable { mutableIntStateOf(shown.year) }
    val title = stringResource(Res.string.pick_season)
    val pickedSeason = remember { FocusRequester() }
    val firstButton = remember { FocusRequester() }
    Surface(
        modifier = Modifier.testTag(TestTags.SEASON_DIALOG).semantics { paneTitle = title },
        shape = AlertDialogDefaults.shape,
        color = AlertDialogDefaults.containerColor,
        tonalElevation = AlertDialogDefaults.TonalElevation,
    ) {
        Column(
            modifier = Modifier.padding(vertical = AniKansoTheme.spacing.large),
            verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
        ) {
            Text(
                text = title,
                modifier = Modifier.padding(horizontal = AniKansoTheme.spacing.large).semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
            )
            // The buttons stay in sight in a low window. The rows have a padding of their own, which lines them up with the
            // title and leaves room for the longest season at 200% font size.
            Row(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(horizontal = AniKansoTheme.spacing.small)
                    .movesFocus(AllArrows),
            ) {
                Seasons(season, onPick = {
                    season = it
                }, pickedSeason, Modifier.weight(1f, fill = false).widthIn(max = SeasonsWidth))
                YearList(
                    name = stringResource(Res.string.filter_year),
                    years = remember(newestYear) { (newestYear downTo OLDEST_SEASON_YEAR).toList() },
                    picked = year,
                    onPick = { picked -> picked?.let { year = it } },
                    // Tab leaves the years, which are too many to walk through. The arrow keys do that.
                    rowFocus = {
                        next = firstButton
                        previous = pickedSeason
                    },
                )
            }
            FlowRow(
                modifier = Modifier.align(Alignment.End).padding(horizontal = AniKansoTheme.spacing.large),
                horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small, Alignment.End),
            ) {
                DialogButton(stringResource(Res.string.cancel), onDismiss, Modifier.focusRequester(firstButton))
                DialogButton(stringResource(Res.string.ok), onClick = { onPick(Season(season, year)) })
            }
        }
    }
}

/** The four seasons, as the years beside them. [focus] is on the [picked] one. */
@Composable
private fun Seasons(
    picked: MediaSeason,
    onPick: (MediaSeason) -> Unit,
    focus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val name = stringResource(Res.string.filter_season)
    Column(modifier) {
        ListHeading(name)
        Column(
            Modifier.verticalScroll(rememberScrollState()).selectableGroup().semantics { contentDescription = name },
        ) {
            for (season in MediaSeason.entries) {
                ChoiceRow(
                    text = stringResource(season.word),
                    picked = season == picked,
                    onClick = { onPick(season) },
                    modifier = if (season == picked) Modifier.focusRequester(focus) else Modifier,
                )
            }
        }
    }
}

@Composable
private fun DialogButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onClick, modifier = modifier.pointerHoverIcon(PointerIcon.Hand)) { Text(label) }
}

private val SeasonsWidth = 180.dp

/** A dialog is a window of its own, which the app's keyboard handling doesn't reach. */
private val AllArrows =
    LeftAndRight + mapOf(Key.DirectionUp to FocusDirection.Up, Key.DirectionDown to FocusDirection.Down)

/** Such as "Fall 2026". */
internal val Season.text: String
    @Composable get() = stringResource(Res.string.season_of_year, stringResource(season.word), year)

private val MediaSeason.word: StringResource
    get() = when (this) {
        MediaSeason.WINTER -> Res.string.season_winter
        MediaSeason.SPRING -> Res.string.season_spring
        MediaSeason.SUMMER -> Res.string.season_summer
        MediaSeason.FALL -> Res.string.season_fall
    }

@FormFactorPreviews
@Composable
internal fun SeasonPickerPreview() {
    AniKansoPreview {
        // As wide as a dialog is on a phone.
        Box(Modifier.padding(AniKansoTheme.spacing.large).width(320.dp)) {
            SeasonPicker(Season(MediaSeason.FALL, year = 2026), newestYear = 2027, onPick = {}, onDismiss = {})
        }
    }
}
