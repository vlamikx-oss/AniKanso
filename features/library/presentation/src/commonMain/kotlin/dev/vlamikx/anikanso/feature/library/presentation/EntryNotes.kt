// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.delete
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.Appearing
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.ui.groupedCount
import dev.vlamikx.anikanso.feature.library.domain.MAX_NOTES_LENGTH
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.add_notes
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.notes
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.notes_length
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.notes_length_spoken
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.stringResource

/**
 * The [notes] as a text to edit. [onType] gets the text after each change, and [onLeave] the last one when the field goes
 * away. Notes from elsewhere, such as a Sync, show unless something has been typed since the last ones.
 */
@Composable
internal fun NotesRow(
    notes: String,
    onType: (String) -> Unit,
    onLeave: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = rememberTextFieldState(notes)
    fun typed() = text.text.toString()

    // The space around them isn't stored.
    fun isKnown(stored: String) = typed().trim() == stored.trim()

    // Kept with the text, or that would look typed once Android has ended the app and brought it back.
    var known by rememberSaveable { mutableStateOf(notes) }
    // Until what was typed comes back as stored. Meanwhile an earlier text of the user's can still come from there.
    var isWaiting by rememberSaveable { mutableStateOf(false) }
    var shownFromStore by remember { mutableStateOf<String?>(null) }
    SideEffect(notes) {
        when {
            isKnown(notes) -> isWaiting = false

            !isWaiting && isKnown(known) -> {
                text.setTextAndPlaceCursorAtEnd(notes)
                shownFromStore = notes
            }
        }
        known = notes
    }
    val currentOnType by rememberUpdatedState(onType)
    val currentOnLeave by rememberUpdatedState(onLeave)
    LaunchedEffect(text) {
        snapshotFlow { typed() }.drop(1).collect {
            val isTyped = it != shownFromStore
            shownFromStore = null
            if (isTyped) {
                isWaiting = true
                currentOnType(it)
            }
        }
    }
    DisposableEffect(text) { onDispose { if (isWaiting || !isKnown(known)) currentOnLeave(typed()) } }

    val name = stringResource(Res.string.notes)
    Row(modifier.padding(start = RowStartPadding, end = RowEndPadding)) {
        RowIcon(AppIcons.Notes, name, Modifier.width(IconColumn).padding(top = AniKansoTheme.spacing.medium))
        Column(Modifier.weight(1f)) {
            OutlinedTextField(
                state = text,
                modifier = Modifier.fillMaxWidth().leavesOnTab().semantics { contentDescription = name },
                placeholder = { Text(stringResource(Res.string.add_notes)) },
                inputTransformation = NotesLimit,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = MAX_LINES),
                shape = MaterialTheme.shapes.small,
            )
            Appearing(
                value = text.text.length.takeIf { it >= COUNTED_FROM },
                modifier = Modifier.align(Alignment.End),
            ) { NotesLength(it) }
        }
    }
}

@Composable
private fun NotesLength(length: Int) {
    val most = groupedCount(MAX_NOTES_LENGTH)
    val spoken = stringResource(Res.string.notes_length_spoken, groupedCount(length), most)
    val colors = MaterialTheme.colorScheme
    Text(
        text = stringResource(Res.string.notes_length, groupedCount(length), most),
        modifier = Modifier
            .padding(top = AniKansoTheme.spacing.extraSmall)
            .clearAndSetSemantics { contentDescription = spoken },
        color = if (length < MAX_NOTES_LENGTH) colors.onSurfaceVariant else colors.error,
        style = MaterialTheme.typography.bodySmall,
    )
}

/** Tab goes on to the next control, or with Shift to the one before, as everywhere in the sheet. It is no text here. */
@Composable
private fun Modifier.leavesOnTab(): Modifier {
    val focus = LocalFocusManager.current
    return onPreviewKeyEvent { event ->
        if (event.key != Key.Tab || event.isCtrlPressed) return@onPreviewKeyEvent false
        if (event.type == KeyEventType.KeyDown) {
            focus.moveFocus(if (event.isShiftPressed) FocusDirection.Previous else FocusDirection.Next)
        }
        true
    }
}

/** Takes as much of what is typed or pasted as fits, and keeps what was there. */
internal object NotesLimit : InputTransformation {

    override fun TextFieldBuffer.transformInput() {
        val over = length - MAX_NOTES_LENGTH
        if (over <= 0) return
        // An edit that can't make room by itself was more than one, such as a replacement by an input method.
        val added = if (changes.changeCount == 1) changes.getRange(0) else null
        if (added == null || added.max - added.min <= over) {
            revertAllChanges()
            return
        }
        val cut = added.max - over
        // An emoji can be two characters, and half of one is none.
        val start = if (asCharSequence()[cut - 1].isHighSurrogate()) cut - 1 else cut
        delete(start, added.max)
    }
}

private const val MAX_LINES = 8

/** From this length on, the user sees how much is left. */
private const val COUNTED_FROM = 5_500
