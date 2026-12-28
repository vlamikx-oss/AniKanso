// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.component.LabeledAction
import dev.vlamikx.anikanso.core.designsystem.component.LoginCard
import dev.vlamikx.anikanso.core.designsystem.component.Placeholder
import dev.vlamikx.anikanso.core.designsystem.component.StateMessage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.shownIn
import dev.vlamikx.anikanso.core.resources.generated.resources.retry
import dev.vlamikx.anikanso.core.ui.LoadingMessage
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.core.ui.media.MediaCover
import dev.vlamikx.anikanso.core.ui.media.formatAndLength
import dev.vlamikx.anikanso.core.ui.media.icon
import dev.vlamikx.anikanso.core.ui.media.label
import dev.vlamikx.anikanso.core.ui.reason
import dev.vlamikx.anikanso.feature.library.domain.EntryChange
import dev.vlamikx.anikanso.feature.library.domain.StatusOrder
import dev.vlamikx.anikanso.feature.library.domain.TrackedEntry
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.add_to_library
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.adult_hidden
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.adult_hidden_line
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.entry_guest_line
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.entry_guest_title
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.entry_load_failed
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.open_settings
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.remove
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.suggested
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/** What is in the sheet of one title: its entry to edit, or the statuses to add it with. The sheet itself is around it. */
@Composable
internal fun EditEntryScreen(state: EditEntryState, onEvent: (EditEntryEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .testTag(TestTags.EDIT_ENTRY)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = AniKansoTheme.spacing.large),
    ) {
        when (state) {
            EditEntryState.Loading -> Loading()

            EditEntryState.Guest -> LoginCard(
                title = stringResource(Res.string.entry_guest_title),
                line = stringResource(Res.string.entry_guest_line),
                onLogIn = { onEvent(EditEntryEvent.LogInClicked) },
                modifier = Modifier.padding(horizontal = AniKansoTheme.spacing.medium),
            )

            is EditEntryState.Failed -> StateMessage(
                // A sheet is only as tall as its words, and shows no icon with them.
                icon = null,
                title = stringResource(Res.string.entry_load_failed),
                line = state.failure.reason(),
                action = LabeledAction(stringResource(SharedRes.string.retry)) {
                    onEvent(EditEntryEvent.RetryClicked)
                },
            )

            EditEntryState.AdultHidden -> StateMessage(
                // A sheet is only as tall as its words, and shows no icon with them.
                icon = null,
                title = stringResource(Res.string.adult_hidden),
                line = stringResource(Res.string.adult_hidden_line),
                action = LabeledAction(stringResource(Res.string.open_settings)) {
                    onEvent(EditEntryEvent.SettingsClicked)
                },
            )

            is EditEntryState.Title -> {
                Header(state)
                if (state.entry == null) {
                    AddToLibrary(state.media.type, onPick = { onEvent(EditEntryEvent.AddPicked(it)) })
                } else {
                    EntryFields(state, state.entry, onEvent)
                }
            }
        }
    }
}

/** The [entry] of the title, one row a field. */
@Composable
private fun ColumnScope.EntryFields(
    state: EditEntryState.Title,
    entry: TrackedEntry,
    onEvent: (EditEntryEvent) -> Unit,
) {
    val focus = LocalFocusManager.current
    var isInNumbers by remember { mutableStateOf(false) }

    // A tap leaves the focus where it is, and a number that is still being typed would be stored after what was tapped.
    fun storeTypedNumber() {
        if (isInNumbers) focus.clearFocus()
    }
    HorizontalDivider(Modifier.padding(top = AniKansoTheme.spacing.medium))
    StatusRow(
        type = state.media.type,
        selected = entry.status,
        onPick = {
            storeTypedNumber()
            onEvent(EditEntryEvent.StatusPicked(it))
        },
    )
    val onChange: (EntryChange) -> Unit = { onEvent(EditEntryEvent.EntryChanged(it)) }
    Column(Modifier.onFocusChanged { isInNumbers = it.hasFocus }) {
        CountRows(state.media, entry, onChange, Modifier.padding(top = AniKansoTheme.spacing.small))
        if (state.score != null) {
            ScoreRow(
                state = state.score,
                onPick = { onEvent(EditEntryEvent.ScorePicked(it)) },
                onPickSection = { name, value -> onEvent(EditEntryEvent.SectionScorePicked(name, value)) },
                modifier = Modifier.padding(top = AniKansoTheme.spacing.medium),
            )
        }
    }
    DateRow(
        entry = entry,
        today = state.today,
        onChange = onChange,
        modifier = Modifier.padding(top = AniKansoTheme.spacing.medium),
    )
    NotesRow(
        notes = state.notes,
        onType = { onEvent(EditEntryEvent.NotesTyped(it)) },
        onLeave = { onEvent(EditEntryEvent.NotesLeft(it)) },
        modifier = Modifier.padding(top = AniKansoTheme.spacing.medium),
    )
    RemoveButton(
        onClick = {
            storeTypedNumber()
            onEvent(EditEntryEvent.RemoveClicked)
        },
    )
}

@Composable
private fun Header(state: EditEntryState.Title) {
    HeaderLayout(cover = { MediaCover(state.media, Modifier.size(HeaderCoverSize)) }) {
        Text(
            text = state.media.title.shownIn(state.titleLanguage),
            modifier = Modifier.semantics { heading() },
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium,
        )
        val facts = state.media.formatAndLength()
        if (facts.isNotEmpty()) {
            Text(facts, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun HeaderLayout(cover: @Composable () -> Unit, words: @Composable ColumnScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = AniKansoTheme.spacing.large),
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        cover()
        Column(Modifier.weight(1f), Arrangement.spacedBy(AniKansoTheme.spacing.extraSmall), content = words)
    }
}

/**
 * The statuses as icons on one line, in the order of the Library's tabs. The one it has shows its word beside its icon.
 * Where the longest word wouldn't fit there, the word is under the icons, whichever status it is, so that a pick never
 * changes the layout. The others show theirs on a hint.
 */
@Composable
private fun StatusRow(type: MediaType, selected: MediaListStatus, onPick: (MediaListStatus) -> Unit) {
    val words = StatusOrder.associateWith { stringResource(it.label(type)) }
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val density = LocalDensity.current
    val longestWord = remember(words, measurer, style, density) {
        with(density) { words.values.maxOf { measurer.measure(it, style, maxLines = 1).size.width }.toDp() }
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AniKansoTheme.spacing.small)
            .padding(top = AniKansoTheme.spacing.medium),
    ) {
        val others = LocalMinimumInteractiveComponentSize.current * (StatusOrder.size - 1)
        val besideIcon = longestWord + SelectedIconWidth + others <= maxWidth
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for ((status, word) in words) {
                    StatusOption(status, word, status == selected, showsWord = besideIcon, onClick = { onPick(status) })
                }
            }
            if (!besideIcon) WordUnderIcon(words.getValue(selected), StatusOrder.indexOf(selected))
        }
    }
}

@Composable
private fun StatusOption(
    status: MediaListStatus,
    word: String,
    selected: Boolean,
    showsWord: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    ControlHint(word) { label ->
        Surface(
            selected = selected,
            onClick = onClick,
            modifier = label.semantics { role = Role.RadioButton }.pointerHoverIcon(PointerIcon.Hand),
            shape = CircleShape,
            color = if (selected) colors.secondaryContainer else Color.Transparent,
            contentColor = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
        ) {
            Row(
                modifier = Modifier.heightIn(min = OptionHeight).padding(horizontal = AniKansoTheme.spacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(status.icon.painter(filled = selected), contentDescription = null)
                if (selected && showsWord) {
                    Text(
                        text = word,
                        modifier = Modifier.padding(start = WordStart, end = WordEnd).clearAndSetSemantics {},
                        maxLines = 1,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

/** The [word] of the icon at [index] centred under it, or as close to that as the sheet's edges let it. */
@Composable
private fun WordUnderIcon(word: String, index: Int) {
    val iconSpace = LocalMinimumInteractiveComponentSize.current
    Text(
        text = word,
        modifier = Modifier
            // The icon's own label says it already.
            .clearAndSetSemantics {}
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val text = measurable.measure(constraints.copy(minWidth = 0))
                val width = constraints.maxWidth
                val space = iconSpace.toPx()
                val centre = space / 2 + index * (width - space) / (StatusOrder.size - 1)
                val edge = WordEdge.roundToPx().coerceAtMost((width - text.width) / 2)
                val x = (centre - text.width / 2f).roundToInt().coerceIn(edge, width - text.width - edge)
                layout(width, text.height) { text.placeRelative(x, 0) }
            },
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.labelLarge,
    )
}

@Composable
private fun ColumnScope.RemoveButton(onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .align(Alignment.End)
            .padding(top = AniKansoTheme.spacing.medium, end = AniKansoTheme.spacing.small)
            .pointerHoverIcon(PointerIcon.Hand),
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
    ) {
        Icon(AppIcons.Delete.painter(), contentDescription = null, Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
        Text(stringResource(Res.string.remove))
    }
}

/**
 * A tile for each status, as tall as each other in a row whatever their words need. Planning is the suggested one: it
 * stands out and has the keyboard first, so that Enter picks it. Nothing is added before a pick.
 */
@Composable
private fun AddToLibrary(type: MediaType, onPick: (MediaListStatus) -> Unit) {
    val suggested = remember { FocusRequester() }
    SideEffect(suggested) { suggested.requestFocus() }
    val columns = if (LocalDensity.current.fontScale >= LARGE_TEXT) 2 else 3
    Column(
        modifier = Modifier.padding(horizontal = AniKansoTheme.spacing.large).padding(top = RowMargin),
        verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
    ) {
        Text(
            text = stringResource(Res.string.add_to_library),
            modifier = Modifier.padding(bottom = AniKansoTheme.spacing.extraSmall).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        for (row in StatusOrder.chunked(columns)) {
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
            ) {
                for (status in row) {
                    val isSuggested = status == MediaListStatus.PLANNING
                    AddTile(
                        status = status,
                        type = type,
                        suggested = isSuggested,
                        onClick = { onPick(status) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .then(if (isSuggested) Modifier.focusRequester(suggested) else Modifier),
                    )
                }
            }
        }
    }
}

/** A [suggested] one is filled like the main button of a screen, which no selected status is. */
@Composable
private fun AddTile(
    status: MediaListStatus,
    type: MediaType,
    suggested: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val suggestion = stringResource(Res.string.suggested)
    Surface(
        onClick = onClick,
        modifier = modifier
            .semantics {
                role = Role.Button
                if (suggested) stateDescription = suggestion
            }
            .pointerHoverIcon(PointerIcon.Hand),
        shape = MaterialTheme.shapes.large,
        color = if (suggested) colors.primary else colors.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.heightIn(min = TileHeight).padding(AniKansoTheme.spacing.small),
            verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painter = status.icon.painter(filled = true),
                contentDescription = null,
                tint = if (suggested) colors.onPrimary else colors.primary,
            )
            Text(
                text = stringResource(status.label(type)),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

/** Blocks where the title and its entry will be, or the time left while AniList asks the app to wait. */
@Composable
private fun Loading() {
    val wait by LocalAniListCountdown.current.collectAsState(initial = null)
    if (wait != null) {
        LoadingMessage(Modifier.height(WaitingHeight))
        return
    }
    Column(
        // A screen reader hears that something is loading, once.
        modifier = Modifier.clearAndSetSemantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
    ) {
        HeaderLayout(
            cover = {
                Placeholder(Modifier.size(HeaderCoverSize), RoundedCornerShape(AniKansoTheme.sizes.coverCorner))
            },
        ) {
            Placeholder(Modifier.fillMaxWidth(fraction = 0.6f).height(14.dp))
            Placeholder(Modifier.fillMaxWidth(fraction = 0.3f).height(10.dp))
        }
        Column(
            modifier = Modifier.padding(horizontal = AniKansoTheme.spacing.large).padding(top = RowMargin),
            verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
        ) {
            repeat(PLACEHOLDER_ROWS) { Placeholder(Modifier.fillMaxWidth().height(48.dp)) }
        }
    }
}

private val HeaderCoverSize = DpSize(48.dp, 68.dp)
private val RowMargin = 20.dp
private val OptionHeight = 40.dp
private val WordStart = 4.dp
private val WordEnd = 4.dp

/** What the selected status takes on the line besides its word: the icon, and the space around both. */
private val SelectedIconWidth = 48.dp

/** Lines a word under the icons up with the header at the sheet's edges. */
private val WordEdge = 16.dp
private val TileHeight = 72.dp
private val WaitingHeight = 280.dp
private const val PLACEHOLDER_ROWS = 4
private const val LARGE_TEXT = 1.5f
