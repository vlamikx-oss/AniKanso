// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.CoverImage
import dev.vlamikx.anikanso.core.designsystem.component.Placeholder
import dev.vlamikx.anikanso.core.designsystem.motion.Appearing
import dev.vlamikx.anikanso.core.designsystem.motion.Swapping
import dev.vlamikx.anikanso.core.designsystem.motion.unfolding
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.nameIn
import dev.vlamikx.anikanso.core.resources.generated.resources.spoiler
import dev.vlamikx.anikanso.core.ui.PageTitle
import dev.vlamikx.anikanso.core.ui.TonalChip
import dev.vlamikx.anikanso.core.ui.compactCount
import dev.vlamikx.anikanso.core.ui.media.portrait
import dev.vlamikx.anikanso.core.ui.onBottom
import dev.vlamikx.anikanso.feature.credits.domain.CharacterInfo
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.favourite_count
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.spoiler_names
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.view_portrait
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/**
 * The portrait and beside it the names of the character, or their placeholders. A tap on the portrait opens it whole, and
 * one on the name its page on AniList. [onNameBottom] learns where the name ends.
 */
@Composable
internal fun CharacterHeader(
    state: CharacterState,
    onEvent: (CharacterEvent) -> Unit,
    modifier: Modifier = Modifier,
    onNameBottom: (Float) -> Unit = {},
) {
    Swapping(state, modifier, contentKey = { if (it.character == null) "loading" else "character" }) { shown ->
        val character = shown.character
        if (character == null) {
            // The tab below says that something is loading.
            HeaderLayout(
                portrait = { Placeholder(Modifier.size(PortraitWidth, PortraitHeight), portraitShape) },
                modifier = Modifier.clearAndSetSemantics {},
            ) { NamePlaceholders() }
        } else {
            HeaderLayout(portrait = { Portrait(character, onClick = { onEvent(CharacterEvent.PortraitClicked) }) }) {
                Names(character, shown, onEvent, onNameBottom)
            }
        }
    }
}

/** Large text goes below the portrait: beside it, there would be too little room for a word. */
@Composable
private fun HeaderLayout(
    portrait: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    names: @Composable ColumnScope.() -> Unit,
) {
    val gap = AniKansoTheme.spacing.medium
    val namesGap = Arrangement.spacedBy(AniKansoTheme.spacing.extraSmall)
    val isStacked = LocalDensity.current.fontScale >= LARGE_TEXT
    Layout(contents = listOf(portrait, { Column(verticalArrangement = namesGap, content = names) }), modifier) {
            (portraits, columns),
            constraints,
        ->
        val picture = portraits.single().measure(constraints.copy(minWidth = 0, minHeight = 0))
        val start = if (isStacked) {
            IntOffset(0, picture.height + gap.roundToPx())
        } else {
            IntOffset(picture.width + gap.roundToPx(), 0)
        }
        val width = (constraints.maxWidth - start.x).coerceAtLeast(0)
        val column = columns.single().measure(Constraints.fixedWidth(width))
        layout(constraints.maxWidth, maxOf(picture.height, start.y + column.height)) {
            picture.placeRelative(0, 0)
            column.placeRelative(start)
        }
    }
}

@Composable
private fun Portrait(character: PersonCard, onClick: () -> Unit) {
    val image = character.portrait()
    val name = stringResource(Res.string.view_portrait)
    val button = if (image.exists) {
        Modifier.pointerHoverIcon(PointerIcon.Hand).clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = name }
    } else {
        Modifier
    }
    CoverImage(
        image = image,
        contentDescription = null,
        modifier = Modifier
            .testTag(TestTags.PORTRAIT)
            .size(PortraitWidth, PortraitHeight)
            .clip(portraitShape)
            .then(button),
        shape = portraitShape,
    )
}

@Composable
private fun ColumnScope.Names(
    character: PersonCard,
    state: CharacterState,
    onEvent: (CharacterEvent) -> Unit,
    onNameBottom: (Float) -> Unit,
) {
    PageTitle(
        text = character.nameIn(state.nameLanguage),
        onClick = { onEvent(CharacterEvent.OpenOnAniListClicked) },
        modifier = Modifier.onBottom(onNameBottom),
    )
    character.otherName(state.nameLanguage)?.let {
        Text(
            text = it,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
    // The card may have been there before the rest.
    Appearing(visible = state.info != null) {
        state.info?.let { OfInfo(it, showsSpoilers = state.unfolded.spoilerNames, onEvent) }
    }
}

/** The name in Japanese, or in Latin letters below a Japanese one. */
private fun PersonCard.otherName(language: StaffNameLanguage?): String? {
    val shown = nameIn(language)
    return listOfNotNull(name.native, nameIn(StaffNameLanguage.ROMAJI_WESTERN))
        .firstOrNull { it.isNotBlank() && it != shown }
}

@Composable
private fun OfInfo(info: CharacterInfo, showsSpoilers: Boolean, onEvent: (CharacterEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.extraSmall)) {
        if (info.alternativeNames.isNotEmpty()) OtherNames(info.alternativeNames)
        if (info.spoilerNames.isNotEmpty()) {
            Swapping(
                state = showsSpoilers,
                modifier = Modifier.unfolding(MaterialTheme.motionScheme),
                contentKey = { it.toString() },
            ) { isShown ->
                if (isShown) {
                    OtherNames(info.spoilerNames)
                } else {
                    SpoilerNames(onClick = { onEvent(CharacterEvent.SpoilerNamesClicked) })
                }
            }
        }
        info.favourites?.let {
            Text(
                text = pluralStringResource(Res.plurals.favourite_count, it, compactCount(it)),
                modifier = Modifier.padding(top = AniKansoTheme.spacing.extraSmall),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun OtherNames(names: List<String>) {
    Text(
        text = names.joinToString(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun SpoilerNames(onClick: () -> Unit) {
    val focus = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }
    val spoken = stringResource(Res.string.spoiler_names)
    TonalChip(
        label = stringResource(SharedRes.string.spoiler),
        onClick = {
            // The chip goes away, and the keyboard would lose its place on the page with it.
            if (isFocused) focus.moveFocus(FocusDirection.Next)
            onClick()
        },
        modifier = Modifier.onFocusChanged { isFocused = it.isFocused }.semantics { contentDescription = spoken },
        isSpoiler = true,
        isSpoken = false,
    )
}

@Composable
private fun ColumnScope.NamePlaceholders() {
    val gap = AniKansoTheme.spacing.small
    Placeholder(Modifier.padding(top = AniKansoTheme.spacing.medium).size(width = 160.dp, height = 22.dp))
    Placeholder(Modifier.padding(top = gap).size(width = 96.dp, height = 14.dp))
    Placeholder(Modifier.padding(top = gap).size(width = 128.dp, height = 10.dp))
}

private val portraitShape = RoundedCornerShape(AniKansoTheme.sizes.coverCorner)

private val PortraitWidth = 118.dp
private val PortraitHeight = 172.dp

/** The font scale from which the names go below the portrait. */
private const val LARGE_TEXT = 1.5f
