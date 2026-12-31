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
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.nameIn
import dev.vlamikx.anikanso.core.resources.generated.resources.spoiler
import dev.vlamikx.anikanso.core.ui.HeartPill
import dev.vlamikx.anikanso.core.ui.HeartState
import dev.vlamikx.anikanso.core.ui.PageTitle
import dev.vlamikx.anikanso.core.ui.TonalChip
import dev.vlamikx.anikanso.core.ui.compactCount
import dev.vlamikx.anikanso.core.ui.media.portrait
import dev.vlamikx.anikanso.core.ui.onBottom
import dev.vlamikx.anikanso.feature.credits.domain.PersonInfo
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.spoiler_names
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.view_portrait
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/**
 * The portrait and beside it the names of the person, or their placeholders. A studio has a name alone, on a card. A tap
 * on the portrait opens it whole, and one on the name its page on AniList. [onNameBottom] learns where the name ends.
 */
@Composable
internal fun PersonHeader(
    state: PersonState,
    onEvent: (PersonEvent) -> Unit,
    modifier: Modifier = Modifier,
    onNameBottom: (Float) -> Unit = {},
) {
    Swapping(state, modifier, contentKey = { if (it.person == null) "loading" else "person" }) { shown ->
        val person = shown.person
        if (shown.kind == PersonKind.STUDIO) {
            StudioCard(person, shown.info?.favourites, shown.heart, onEvent, onNameBottom)
        } else if (person == null) {
            // The tab below says that something is loading.
            HeaderLayout(
                portrait = { Placeholder(Modifier.size(PortraitWidth, PortraitHeight), portraitShape) },
                modifier = Modifier.clearAndSetSemantics {},
            ) { NamePlaceholders() }
        } else {
            HeaderLayout(portrait = { Portrait(person, onClick = { onEvent(PersonEvent.PortraitClicked) }) }) {
                Names(person, shown, onEvent, onNameBottom)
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
private fun Portrait(person: PersonCard, onClick: () -> Unit) {
    val image = person.portrait()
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
    person: PersonCard,
    state: PersonState,
    onEvent: (PersonEvent) -> Unit,
    onNameBottom: (Float) -> Unit,
) {
    PageTitle(
        text = person.nameIn(state.nameLanguage),
        onClick = { onEvent(PersonEvent.OpenOnAniListClicked) },
        modifier = Modifier.onBottom(onNameBottom),
    )
    person.otherName(state.nameLanguage)?.let {
        Text(
            text = it,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
    // The card may have been there before the rest.
    Appearing(visible = state.info != null) {
        state.info?.let { OfInfo(it, state.heart, showsSpoilers = state.unfolded.spoilerNames, onEvent) }
    }
}

/** The name in Japanese, or in Latin letters below a Japanese one. */
private fun PersonCard.otherName(language: StaffNameLanguage?): String? {
    val shown = nameIn(language)
    return listOfNotNull(name.native, nameIn(StaffNameLanguage.ROMAJI_WESTERN))
        .firstOrNull { it.isNotBlank() && it != shown }
}

@Composable
private fun OfInfo(info: PersonInfo, heart: HeartState?, showsSpoilers: Boolean, onEvent: (PersonEvent) -> Unit) {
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
                    SpoilerNames(onClick = { onEvent(PersonEvent.SpoilerNamesClicked) })
                }
            }
        }
        val belowNames = Modifier.padding(top = AniKansoTheme.spacing.extraSmall)
        if (heart != null) {
            HeartPill(
                heart = heart,
                count = info.favourites?.let { compactCount(it) },
                countInWords = info.favourites?.let { favouriteCount(it) },
                onClick = { onEvent(PersonEvent.HeartClicked) },
                modifier = belowNames,
            )
        } else {
            info.favourites?.let { Favourites(it, belowNames) }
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
    NamePlaceholder(Modifier.padding(top = AniKansoTheme.spacing.medium))
    Placeholder(Modifier.padding(top = gap).size(width = 96.dp, height = 14.dp))
    Placeholder(Modifier.padding(top = gap).size(width = 128.dp, height = 10.dp))
}

private val portraitShape = RoundedCornerShape(AniKansoTheme.sizes.coverCorner)

private val PortraitWidth = 118.dp
private val PortraitHeight = 172.dp

/** The font scale from which the names go below the portrait, and the tabs are as wide as their words. */
internal const val LARGE_TEXT = 1.5f
