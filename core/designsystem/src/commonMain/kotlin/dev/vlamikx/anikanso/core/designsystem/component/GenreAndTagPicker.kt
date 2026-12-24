// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.window.core.layout.WindowSizeClass
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.roundToInt

/**
 * Picks the genres and the tags that titles must have, and those that they must not: a bottom sheet on a narrow window,
 * and a dialog from 600 dp. A click on a name includes it, a second one excludes it, and a third one turns it off.
 *
 * It opens on [genres] and [tags], and [onClose] gets what is picked once someone closes it. Until then it keeps the
 * picks itself, also when the device is turned. Without [hasTags] it has the genres alone.
 *
 * While [options] is null it shows placeholders, or [instead] if there is any, such as why they couldn't be loaded.
 */
@OptIn(ExperimentalMaterial3Api::class) // The sheet and the dialog. Every opt-in is allowed where needed (ADR-0014).
@Composable
fun GenreAndTagPicker(
    options: GenreAndTagOptions?,
    genres: Picks,
    tags: Picks,
    onClose: (genres: Picks, tags: Picks) -> Unit,
    modifier: Modifier = Modifier,
    hasTags: Boolean = true,
    instead: (@Composable () -> Unit)? = null,
) {
    // Out here, so that it stays when a resized window turns the sheet into the dialog.
    val state = rememberGenreAndTagPickerState(genres, tags)
    val close = { onClose(state.genres, state.tags) }
    if (isWideEnoughForDialog()) {
        // In a low window there would be no room left for the field. There the system moves the dialog instead.
        val aboveKeyboard = if (isHighEnoughForField()) Modifier.imePadding() else Modifier
        BasicAlertDialog(
            onDismissRequest = close,
            modifier = modifier,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            PickerDialog(state, options, hasTags, onDone = close, modifier = aboveKeyboard, instead = instead)
        }
    } else {
        ModalBottomSheet(
            onDismissRequest = close,
            modifier = modifier,
            sheetState = rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        ) {
            PickerContent(state, options, hasTags, Modifier.sheetHeight().imePadding(), instead = instead)
        }
    }
}

/** What someone does in the picker, until it closes. */
@Stable
internal class GenreAndTagPickerState(
    genres: MutableState<Picks>,
    tags: MutableState<Picks>,
    showsTags: MutableState<Boolean>,
    /** What the names are filtered by, on both tabs. */
    val filter: TextFieldState,
) {
    var genres by genres
    var tags by tags

    /** Whether the tab of the tags is open. */
    var showsTags by showsTags
}

@Composable
private fun rememberGenreAndTagPickerState(genres: Picks, tags: Picks): GenreAndTagPickerState {
    val pickedGenres = rememberSaveable(stateSaver = Picks.Saver) { mutableStateOf(genres) }
    val pickedTags = rememberSaveable(stateSaver = Picks.Saver) { mutableStateOf(tags) }
    val showsTags = rememberSaveable { mutableStateOf(false) }
    val filter = rememberTextFieldState()
    return remember(pickedGenres, pickedTags, showsTags, filter) {
        GenreAndTagPickerState(pickedGenres, pickedTags, showsTags, filter)
    }
}

@Composable
private fun isWideEnoughForDialog(): Boolean = currentWindowAdaptiveInfoV2().windowSizeClass
    .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)

/** Whether a field can stay while the names scroll. A phone on its side has no room for that. */
@Composable
internal fun isHighEnoughForField(): Boolean = currentWindowAdaptiveInfoV2().windowSizeClass
    .isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)

/** The dialog itself, as tall whatever the names are filtered by. */
@Composable
private fun PickerDialog(
    state: GenreAndTagPickerState,
    options: GenreAndTagOptions?,
    hasTags: Boolean,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    instead: (@Composable () -> Unit)? = null,
) {
    Surface(
        modifier = modifier
            .padding(vertical = AniKansoTheme.spacing.medium)
            .widthIn(max = MaxDialogWidth)
            .heightIn(max = MaxDialogHeight)
            .fillMaxHeight(),
        shape = AlertDialogDefaults.shape,
        color = AlertDialogDefaults.containerColor,
    ) {
        PickerContent(
            state = state,
            options = options,
            hasTags = hasTags,
            modifier = Modifier.padding(top = AniKansoTheme.spacing.small),
            onDone = onDone,
            instead = instead,
        )
    }
}

/**
 * The height of what is in the sheet: always the same share of the window, so that the sheet doesn't move while the
 * names are filtered. The on-screen keyboard lifts it as far as there is room.
 */
@Composable
private fun Modifier.sheetHeight(): Modifier {
    val keyboard = WindowInsets.ime
    return layout { measurable, constraints ->
        val wanted = (constraints.maxHeight * SHEET_SHARE).roundToInt() + keyboard.getBottom(this)
        val height = wanted.coerceAtMost(constraints.maxHeight)
        val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}

private const val SHEET_SHARE = 0.78f
private val MaxDialogWidth = 560.dp
private val MaxDialogHeight = 640.dp

@FormFactorPreviews
@Composable
internal fun GenrePickerPreview() {
    PickerPreview(genres = Picks(included = setOf("Action"), excluded = setOf("Ecchi")))
}

@FormFactorPreviews
@Composable
internal fun TagPickerPreview() {
    PickerPreview(tags = Picks(included = setOf("Iyashikei", "Space"), excluded = setOf("Tragedy")), showsTags = true)
}

@FormFactorPreviews
@Composable
internal fun GenresAlonePickerPreview() {
    PickerPreview(hasTags = false, filter = "co")
}

@FormFactorPreviews
@Composable
internal fun LoadingPickerPreview() {
    PickerPreview(options = null)
}

/** In the place where the sheet or the dialog would be: a preview draws no other window than its own. */
@OptIn(ExperimentalMaterial3Api::class) // The look of a sheet.
@Composable
private fun PickerPreview(
    options: GenreAndTagOptions? = PreviewOptions,
    genres: Picks = Picks(),
    tags: Picks = Picks(),
    showsTags: Boolean = false,
    hasTags: Boolean = true,
    filter: String = "",
) {
    val state = remember {
        GenreAndTagPickerState(
            mutableStateOf(genres),
            mutableStateOf(tags),
            mutableStateOf(showsTags),
            TextFieldState(filter),
        )
    }
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            Box {
                if (isWideEnoughForDialog()) {
                    PickerDialog(state, options, hasTags, onDone = {}, Modifier.align(Alignment.Center))
                } else {
                    Surface(
                        modifier = Modifier.align(Alignment.BottomCenter),
                        shape = BottomSheetDefaults.ExpandedShape,
                        color = BottomSheetDefaults.ContainerColor,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            BottomSheetDefaults.DragHandle()
                            PickerContent(state, options, hasTags, Modifier.sheetHeight())
                        }
                    }
                }
            }
        }
    }
}

private val PreviewOptions = GenreAndTagOptions(
    genres = (
        "Action, Adventure, Comedy, Drama, Ecchi, Fantasy, Horror, Mahou Shoujo, Mecha, Music, Mystery, " +
            "Psychological, Romance, Sci-Fi, Slice of Life, Sports, Supernatural, Thriller"
        ).split(", ").toImmutableList(),
    tags = persistentListOf(
        TagGroup("Cast · Main Cast", persistentListOf("Ensemble Cast", "Female Protagonist", "Male Protagonist")),
        TagGroup("Setting · Universe", persistentListOf("Afterlife", "Post-Apocalyptic", "Space", "Virtual World")),
        TagGroup("Theme · Drama", persistentListOf("Conspiracy", "Revenge", "Tragedy")),
        TagGroup("Theme · Slice of Life", persistentListOf("Agriculture", "Cute Girls Doing Cute Things", "Iyashikei")),
    ),
)
