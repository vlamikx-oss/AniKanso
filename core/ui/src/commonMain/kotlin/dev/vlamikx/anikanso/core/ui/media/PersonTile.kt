// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.component.CoverImage
import dev.vlamikx.anikanso.core.designsystem.component.Placeholder
import dev.vlamikx.anikanso.core.designsystem.component.StoredImage
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonImage
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.nameIn

/** The narrowest column of a grid of [PersonTile]s: three on a phone. */
val PersonTileMinWidth = 112.dp

/**
 * A character or a staff member in a grid of [PersonTileMinWidth] columns: the portrait, and two lines for the name,
 * which is in [nameLanguage], or in a Guest's when that is null.
 *
 * Without [onClick] it does nothing, but the keyboard still reaches it, so that it can walk through the grid.
 */
@Composable
fun PersonTile(
    person: PersonCard,
    nameLanguage: StaffNameLanguage?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    OpenableArea(onClick, modifier, shape = PortraitShape) { PersonTileFace(person, nameLanguage) }
}

/** What a [PersonTile] shows, for a tile that does something else than open the person, as [MediaPosterFace] is. */
@Composable
fun PersonTileFace(person: PersonCard, nameLanguage: StaffNameLanguage?, modifier: Modifier = Modifier) {
    val shownName = person.nameIn(nameLanguage)
    PersonTileLayout(
        // Here too: the name may be outside where the window cuts the tile off.
        modifier = modifier.semantics { contentDescription = shownName },
        portrait = {
            CoverImage(person.portrait(), contentDescription = null, Modifier.fillMaxSize(), PortraitShape)
        },
        name = { PersonTileName(shownName) },
    )
}

/** What a [PersonTile] leaves room for while its grid is loading. */
@Composable
fun PersonTilePlaceholder(modifier: Modifier = Modifier) {
    PersonTileLayout(
        modifier = modifier,
        portrait = { Placeholder(Modifier.fillMaxSize(), PortraitShape) },
        name = {
            // As tall as a name at any font size, so nothing below moves once the grid has loaded.
            PersonTileName(text = "", Modifier.clearAndSetSemantics {})
            Placeholder(Modifier.padding(top = AniKansoTheme.spacing.extraSmall).size(width = 80.dp, height = 12.dp))
        },
    )
}

/** A studio, which has no picture: its name on a line. Without [onClick] it is as a [PersonTile] is. */
@Composable
fun StudioRow(studio: PersonCard, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    OpenableArea(onClick, modifier.fillMaxWidth()) { StudioRowFace(studio) }
}

/** What a [StudioRow] shows, for a row that does something else than open the studio, as [MediaPosterFace] is. */
@Composable
fun StudioRowFace(studio: PersonCard, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
        // A studio's name is the same in every language.
        Text(studio.nameIn(language = null), style = MaterialTheme.typography.titleMedium)
    }
}

/** What a [StudioRow] leaves room for while its list is loading. */
@Composable
fun StudioRowPlaceholder(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
        Placeholder(Modifier.size(width = 160.dp, height = 14.dp))
    }
}

@Composable
private fun PersonTileLayout(
    portrait: @Composable () -> Unit,
    name: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small)) {
        Box(Modifier.fillMaxWidth().aspectRatio(PORTRAIT_RATIO)) { portrait() }
        Box { name() }
    }
}

/** Always two lines tall, so that the tiles of a grid's line are all as tall as each other. */
@Composable
private fun PersonTileName(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        minLines = NAME_LINES,
        maxLines = NAME_LINES,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.titleSmall,
    )
}

/** The portrait of this person, as [CoverImage] draws it. */
fun PersonCard.portrait(): StoredImage = StoredImage.portrait(image?.medium, image?.large)

internal val PortraitShape
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.shapes.medium

/** The width of a portrait to its height. */
private const val PORTRAIT_RATIO = 0.85f
private const val NAME_LINES = 2

/** People with a picture, without one and with a long name, one still loading, and studios. */
@FormFactorPreviews
@Composable
internal fun PersonTilePreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            AdaptiveGrid(
                minColumnWidth = PersonTileMinWidth,
                contentPadding = PaddingValues(AniKansoTheme.spacing.medium),
            ) {
                items(PreviewPeople.size) { PersonTile(PreviewPeople[it], nameLanguage = null) }
                item { PersonTilePlaceholder() }
                item(span = { GridItemSpan(maxLineSpan) }) { StudioRow(PreviewStudio) }
                item(span = { GridItemSpan(maxLineSpan) }) { StudioRowPlaceholder() }
            }
        }
    }
}

private val PreviewStudio = PersonCard(PersonKind.STUDIO, id = 1, name = PersonName(full = "Studio Paperlantern"))

internal val PreviewPeople = listOf(
    previewPerson("Minato", "Shiosaki", image = "https://example.com/person.png"),
    previewPerson("Isolde", "Quillfeather-Montgomery of the Northern Lighthouse", image = null),
    previewPerson("Orochi", last = null, image = "https://example.com/person.png"),
)

private fun previewPerson(first: String, last: String?, image: String?) = PersonCard(
    kind = PersonKind.STAFF,
    id = first.length,
    name = PersonName(first = first, last = last),
    image = image?.let { PersonImage(medium = it, large = it) },
)
