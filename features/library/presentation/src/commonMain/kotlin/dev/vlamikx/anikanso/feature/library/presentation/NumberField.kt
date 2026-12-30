// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.selectAll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.no_score_mark
import kotlinx.coroutines.flow.filterIsInstance
import org.jetbrains.compose.resources.stringResource

/**
 * A box with a short number to type over, which a screen reader calls [name]. [onDone] runs when the typing ends: on
 * Enter or the keyboard's Done, once the focus is elsewhere, and when the box goes away with the focus in it.
 *
 * One that isn't [boxed] shows its box only while it has the focus or the mouse, and its number starts at its left.
 */
@Composable
internal fun NumberField(
    text: NumberText,
    name: String,
    input: NumberInput,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    boxed: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.titleLarge
    val keyboard = LocalSoftwareKeyboardController.current
    val currentOnDone by rememberUpdatedState(onDone)
    var focused by remember { mutableStateOf(false) }
    val interactions = remember { MutableInteractionSource() }
    SelectForTyping(text, interactions, focused)
    DisposableEffect(Unit) { onDispose { if (focused) currentOnDone() } }

    val sidePadding = sidePadding(boxed)
    val width = max(MinWidth, with(LocalDensity.current) { style.fontSize.toDp() * WIDEST_NUMBER_EM } + sidePadding * 2)
    BasicTextField(
        state = text.state,
        modifier = modifier
            .width(width)
            .semantics { contentDescription = name }
            .onFocusChanged {
                val left = focused && !it.isFocused
                focused = it.isFocused
                if (left) currentOnDone()
            },
        inputTransformation = input,
        textStyle = style.copy(color = colors.onSurface, textAlign = if (boxed) TextAlign.Center else TextAlign.Start),
        keyboardOptions = KeyboardOptions(keyboardType = input.keyboard, imeAction = ImeAction.Done),
        onKeyboardAction = {
            keyboard?.hide()
            currentOnDone()
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        interactionSource = interactions,
        cursorBrush = SolidColor(colors.primary),
        decorator = { field ->
            NumberBox(focused, boxed, interactions) {
                field()
                if (!focused && text.typed.isEmpty()) NoNumber(style)
            }
        },
    )
}

/** Has the next digit replace the number, once the field gets the focus or a tap. */
@Composable
private fun SelectForTyping(text: NumberText, interactions: InteractionSource, focused: Boolean) {
    // A frame later, or the click that gave the focus would place the cursor after.
    SideEffect(focused, text.revision) { if (focused) text.state.edit { selectAll() } }
    // The same for a tap on it later. After Done the focus is still here.
    LaunchedEffect(interactions, text) {
        interactions.interactions.filterIsInstance<PressInteraction.Release>().collect {
            withFrameNanos {}
            if (!text.isTyping) text.state.edit { selectAll() }
        }
    }
}

@Composable
private fun NumberBox(
    focused: Boolean,
    boxed: Boolean,
    interactions: InteractionSource,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val hovered by interactions.collectIsHoveredAsState()
    Surface(
        shape = MaterialTheme.shapes.small,
        color = colors.surface.copy(alpha = 0f),
        border = when {
            focused -> BorderStroke(2.dp, colors.primary)
            boxed || hovered -> BorderStroke(1.dp, colors.outline)
            else -> null
        },
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = if (boxed) BoxHeight else PlainHeight)
                .padding(horizontal = sidePadding(boxed)),
            contentAlignment = if (boxed) Alignment.Center else Alignment.CenterStart,
            content = content,
        )
    }
}

@Composable
private fun NoNumber(style: TextStyle) = Text(
    text = stringResource(Res.string.no_score_mark),
    // To a screen reader the box is empty.
    modifier = Modifier.clearAndSetSemantics {},
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    style = style,
)

@Composable
@ReadOnlyComposable
private fun sidePadding(boxed: Boolean): Dp =
    if (boxed) AniKansoTheme.spacing.small else AniKansoTheme.spacing.extraSmall

/** What can be typed in a [NumberField]. Anything else leaves the number as it was. */
internal enum class NumberInput(private val pattern: Regex, val keyboard: KeyboardType) : InputTransformation {

    /** Up to 3 digits. */
    Whole(Regex("""\d{0,3}"""), KeyboardType.Number),

    /** As many digits as a count of episodes, chapters or volumes can have. */
    Count(Regex("""\d{0,5}"""), KeyboardType.Number),

    /** Up to 2 digits with tenths, after a point or a comma, whichever the keyboard has. */
    Tenths(Regex("""\d{0,2}([.,]\d?)?"""), KeyboardType.Decimal),
    ;

    override fun TextFieldBuffer.transformInput() {
        if (!pattern.matches(asCharSequence())) revertAllChanges()
    }
}

private val MinWidth = 76.dp
private val BoxHeight = 56.dp
private val PlainHeight = 48.dp

/** How wide "100" is, in font sizes. */
private const val WIDEST_NUMBER_EM = 2f
