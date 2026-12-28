// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.description

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.StateLayer
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.show_spoiler
import dev.vlamikx.anikanso.core.resources.generated.resources.spoiler
import org.jetbrains.compose.resources.stringResource

/**
 * A description of a title or a person, in AniList's [html]. It can be selected. A link in it opens its screen in the app
 * through [LocalInAppLinks], and any other calls [onOpenLink] with its address.
 *
 * A spoiler is a chip until its number, from 0, is in [revealedSpoilers]. A tap on it calls [onRevealSpoiler].
 */
@Composable
fun DescriptionText(
    html: String,
    revealedSpoilers: Set<Int>,
    onRevealSpoiler: (Int) -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    onTextLayout: (TextLayoutResult) -> Unit = {},
) {
    val chipLabel = stringResource(Res.string.spoiler)
    val linkStyles = linkStyles()
    val openInApp by rememberUpdatedState(LocalInAppLinks.current)
    val openLink by rememberUpdatedState(onOpenLink)
    val (text, hidden) = remember(html, revealedSpoilers, chipLabel, linkStyles) {
        val hidden = mutableListOf<Int>()
        val text = parseDescription(html, linkStyles, { if (!openInApp(it)) openLink(it) }, revealedSpoilers) { index ->
            hidden += index
            // The label is what a copy of the text has in place of the chip.
            appendInlineContent(chipId(index), chipLabel)
        }
        text to hidden
    }
    val chipSize = chipPlaceholder(chipLabel)
    val chips = hidden.associate { index ->
        chipId(index) to InlineTextContent(chipSize) { label ->
            SpoilerChip(label, onClick = { onRevealSpoiler(index) })
        }
    }
    SelectionContainer(modifier) {
        Text(
            text = text,
            overflow = TextOverflow.Ellipsis,
            maxLines = maxLines,
            inlineContent = chips,
            onTextLayout = onTextLayout,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun SpoilerChip(label: String, onClick: () -> Unit) {
    val focus = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }
    // A selection takes the text, and not the chips in it.
    DisableSelection {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(MaterialTheme.shapes.extraSmall)
                .background(MaterialTheme.colorScheme.tertiaryContainer)
                .onFocusChanged { isFocused = it.isFocused }
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(onClickLabel = stringResource(Res.string.show_spoiler), role = Role.Button) {
                    // The chip goes away, and the keyboard would lose its place on the page with it.
                    if (isFocused) focus.moveFocus(FocusDirection.Next)
                    onClick()
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                maxLines = 1,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

/** As wide as [label] with a margin, and as high as a line, so that the lines stay evenly apart. */
@Composable
private fun chipPlaceholder(label: String): Placeholder {
    val style = MaterialTheme.typography.labelMedium
    val lineHeight = MaterialTheme.typography.bodyMedium.lineHeight
    val margin = AniKansoTheme.spacing.small
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    return remember(label, style, lineHeight, margin, density, measurer) {
        val width = with(density) {
            (measurer.measure(label, style, maxLines = 1).size.width + 2 * margin.roundToPx()).toSp()
        }
        Placeholder(width, lineHeight, PlaceholderVerticalAlign.TextCenter)
    }
}

@Composable
private fun linkStyles(): TextLinkStyles {
    val color = MaterialTheme.colorScheme.primary
    return remember(color) {
        TextLinkStyles(
            style = SpanStyle(color = color, textDecoration = TextDecoration.Underline),
            focusedStyle = SpanStyle(background = color.copy(alpha = StateLayer.FOCUSED_ALPHA)),
            hoveredStyle = SpanStyle(background = color.copy(alpha = StateLayer.HOVERED_ALPHA)),
            pressedStyle = SpanStyle(background = color.copy(alpha = StateLayer.PRESSED_ALPHA)),
        )
    }
}

private fun chipId(index: Int) = "spoiler-$index"

/** One spoiler hidden, and the same text with it shown. */
@FormFactorPreviews
@Composable
internal fun DescriptionTextPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.padding(AniKansoTheme.spacing.medium),
                verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.large),
            ) {
                for (revealed in listOf(emptySet(), setOf(0))) {
                    DescriptionText(PREVIEW_HTML, revealed, onRevealSpoiler = {}, onOpenLink = {})
                }
            }
        }
    }
}

private const val PREVIEW_HTML = "<p>A post office at the end of a pier sends letters to <i>the past</i>, and " +
    "<b>nobody</b> there knows who built it.<br><br><br />The one who did is " +
    "<span class='markdown_spoiler'><span>the clerk&#039;s own grandchild</span></span>, as the last letter says.</p>" +
    "<p>(Source: <a href='https://example.com/'>The Pier Gazette</a>)</p>"
