// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.vlamikx.anikanso.core.designsystem.component.ReorderHandleSize
import dev.vlamikx.anikanso.core.designsystem.component.ReorderableAdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.component.Tooltip
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.resources.generated.resources.load_failure_offline
import dev.vlamikx.anikanso.core.ui.media.MediaPosterFace
import dev.vlamikx.anikanso.core.ui.media.PersonTileFace
import dev.vlamikx.anikanso.core.ui.media.StudioRowFace
import dev.vlamikx.anikanso.feature.profile.domain.Favourite
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.edit_order
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.edit_order_cancel
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.edit_order_done
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.edit_order_hint
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

// What Favourites shows to put a tab in order.

/** Starts putting the open tab in order. It turns while that [is loading][isLoading], and needs AniList to be reachable. */
@Composable
internal fun EditOrderButton(isLoading: Boolean, isOnline: Boolean, onClick: () -> Unit) {
    OnlineOnly(isOnline) { modifier ->
        TextButton(onClick = onClick, modifier = modifier, enabled = isOnline) {
            if (isLoading) {
                ButtonSpinner()
            } else {
                Icon(
                    AppIcons.EditOrder.painter(filled = true),
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
            }
            Text(
                stringResource(Res.string.edit_order),
                Modifier.padding(start = ButtonDefaults.IconSpacing),
                maxLines = 1,
            )
        }
    }
}

/** In the place of the button's icon. It stands still in a preview, whose screenshot would wait for it to end. */
@Composable
private fun ButtonSpinner() {
    val modifier = Modifier.size(ButtonDefaults.IconSize)
    if (LocalInspectionMode.current) {
        CircularProgressIndicator(progress = { STILL_PROGRESS }, modifier, strokeWidth = SpinnerStroke)
    } else {
        CircularProgressIndicator(modifier, strokeWidth = SpinnerStroke)
    }
}

/** In place of the top bar while a tab is put in order. Back, which on the desktop is also Escape, cancels too. */
@OptIn(ExperimentalMaterial3Api::class) // `TopAppBar`. Every opt-in is allowed where an API needs it (ADR-0014).
@Composable
internal fun EditOrderTopBar(isOnline: Boolean, onCancel: () -> Unit, onDone: () -> Unit) {
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), onBackCompleted = onCancel)
    // The button that had the focus has gone. Without this, Tab would start again outside this screen.
    val focus = remember { FocusRequester() }
    SideEffect(focus) { focus.requestFocus() }
    val title = stringResource(Res.string.edit_order)
    TopAppBar(
        // A screen reader says what the screen has turned into.
        modifier = Modifier.semantics { paneTitle = title },
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            TextButton(onCancel, Modifier.focusRequester(focus).pointerHoverIcon(PointerIcon.Hand)) {
                Text(stringResource(Res.string.edit_order_cancel), maxLines = 1)
            }
        },
        actions = {
            OnlineOnly(isOnline) { modifier ->
                Button(onDone, modifier.padding(horizontal = AniKansoTheme.spacing.small), enabled = isOnline) {
                    Text(stringResource(Res.string.edit_order_done), maxLines = 1)
                }
            }
        },
    )
}

/** A button that is disabled while offline, and says why. */
@Composable
private fun OnlineOnly(isOnline: Boolean, button: @Composable (Modifier) -> Unit) {
    val current by rememberUpdatedState(button)
    // The same button with the tooltip and without it.
    val moving = remember { movableContentOf { modifier: Modifier -> current(modifier) } }
    if (isOnline) {
        moving(Modifier.pointerHoverIcon(PointerIcon.Hand))
    } else {
        val offline = stringResource(SharedRes.string.load_failure_offline)
        Tooltip(offline) { moving(Modifier.semantics { stateDescription = offline }) }
    }
}

@Composable
internal fun EditOrderHint(modifier: Modifier = Modifier) {
    Text(
        stringResource(Res.string.edit_order_hint),
        modifier.padding(
            start = AniKansoTheme.spacing.medium,
            top = AniKansoTheme.spacing.small,
            end = AniKansoTheme.spacing.medium,
            bottom = AniKansoTheme.spacing.small,
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium,
    )
}

/** The tab as the Viewer puts it in order. It takes the place of the tab's own grid, at the [state] that was scrolled to. */
@Composable
internal fun EditOrderGrid(
    kind: FavouriteKind,
    order: EditOrder.Editing,
    state: LazyGridState,
    onEvent: (FavouritesEvent) -> Unit,
    contentPadding: PaddingValues,
) {
    ReorderableAdaptiveGrid(
        items = order.items,
        key = { it.id },
        onReorder = { onEvent(FavouritesEvent.OrderChanged(it)) },
        modifier = Modifier.fillMaxSize(),
        minColumnWidth = kind.columnWidth,
        state = state,
        contentPadding = contentPadding + PaddingValues(
            start = AniKansoTheme.spacing.medium,
            // The hint above keeps a gap of its own.
            top = AniKansoTheme.spacing.small,
            end = AniKansoTheme.spacing.medium,
            bottom = AniKansoTheme.spacing.medium,
        ),
        lineGap = kind.lineGap,
    ) { favourite ->
        val modifier = Modifier.testTag(TestTags.FAVOURITE)
        when (favourite) {
            is Favourite.Media ->
                // It is a Favourite, whatever the average score is.
                MediaPosterFace(favourite.card.copy(weightedScore = null), order.titleLanguage, modifier)

            is Favourite.Person -> when (favourite.card.kind) {
                PersonKind.CHARACTER, PersonKind.STAFF ->
                    PersonTileFace(favourite.card, order.nameLanguage, modifier)

                // The name ends before the handle.
                PersonKind.STUDIO -> StudioRowFace(favourite.card, modifier.padding(end = ReorderHandleSize))
            }
        }
    }
}

private val SpinnerStroke = 2.dp

private const val STILL_PROGRESS = 0.75f
