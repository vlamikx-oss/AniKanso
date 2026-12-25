// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.generated.resources.Res
import dev.vlamikx.anikanso.core.designsystem.generated.resources.clear
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import org.jetbrains.compose.resources.stringResource

/**
 * The text field of a screen that searches, in the place of its top bar. [placeholder] says what it searches while it is
 * empty, and a button clears what was typed. [backButton] leaves the search.
 *
 * The screen reads what is typed from [text]. [onSearch] runs on Enter, or the search key of an on-screen keyboard, which
 * then goes away. With [focusOnOpen] the field has the focus when the screen opens, but not when someone comes back to it.
 * [fieldModifier] is for the text field alone, such as its test tag.
 */
// `TopAppBar` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchField(
    text: TextFieldState,
    placeholder: String,
    onSearch: () -> Unit,
    backButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    fieldModifier: Modifier = Modifier,
    focusOnOpen: Boolean = false,
) {
    val focusRequester = remember { FocusRequester() }
    if (focusOnOpen) FocusOnce(focusRequester)
    Column(modifier) {
        TopAppBar(
            title = {
                QueryField(text, placeholder, onSearch, fieldModifier.fillMaxWidth().focusRequester(focusRequester))
            },
            navigationIcon = backButton,
            actions = {
                if (text.text.isNotEmpty()) {
                    ClearButton(
                        onClick = {
                            text.clearText()
                            // The button is gone with the text, and what someone does next is type.
                            focusRequester.requestFocus()
                        },
                    )
                }
            },
        )
        HorizontalDivider()
    }
}

@Composable
private fun QueryField(text: TextFieldState, placeholder: String, onSearch: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyLarge
    val keyboard = LocalSoftwareKeyboardController.current
    BasicTextField(
        state = text,
        modifier = modifier,
        textStyle = style.copy(color = colors.onSurface),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        onKeyboardAction = {
            keyboard?.hide()
            onSearch()
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(colors.primary),
        decorator = { field ->
            // As tall as a finger needs, though the text isn't.
            Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                if (text.text.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = style,
                    )
                }
                field()
            }
        },
    )
}

@Composable
internal fun ClearButton(onClick: () -> Unit) {
    ControlHint(stringResource(Res.string.clear)) { label ->
        IconButton(onClick = onClick, modifier = label.pointerHoverIcon(PointerIcon.Hand)) {
            Icon(AppIcons.Clear.painter(), contentDescription = null)
        }
    }
}

/** Asks for the focus the first time the screen shows, and never again while the screen can be come back to. */
@Composable
private fun FocusOnce(focusRequester: FocusRequester) {
    var focused by rememberSaveable { mutableStateOf(false) }
    SideEffect(focusRequester) {
        if (!focused) focusRequester.requestFocus()
        focused = true
    }
}

@FormFactorPreviews
@Composable
internal fun SearchFieldPreview() {
    AniKansoPreview {
        Surface {
            Column {
                PreviewField("")
                PreviewField("Harbour Lights")
                PreviewField(
                    "I Was Reborn as the Weather Forecast and Now Everyone Plans Their Picnics Around Me",
                )
            }
        }
    }
}

@Composable
private fun PreviewField(text: String) {
    SearchField(
        text = remember { TextFieldState(text) },
        placeholder = "Search anime, manga, characters, staff",
        onSearch = {},
        backButton = {
            IconButton(onClick = {}) { Icon(AppIcons.Back.painter(), contentDescription = PREVIEW_BACK) }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

private const val PREVIEW_BACK = "Back"
