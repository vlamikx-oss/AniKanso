// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexAlignItems
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexBoxScope
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Lays [content] out side by side while it fits, and moves what doesn't fit to the next line. A picture and its facts
 * sit next to each other on a wide window and stack on a narrow one, with no breakpoint to pick.
 */
@Composable
fun WrappingRow(
    modifier: Modifier = Modifier,
    spacing: Dp = AniKansoTheme.spacing.medium,
    content: @Composable WrappingRowScope.() -> Unit,
) {
    FlexBox(
        modifier = modifier,
        config = {
            wrap(FlexWrap.Wrap)
            alignItems(FlexAlignItems.Start)
            gap(spacing)
        },
    ) {
        WrappingRowScopeImpl(this).content()
    }
}

/** What a child of [WrappingRow] can ask for. */
@Stable
interface WrappingRowScope {
    /** Takes the rest of the line's width, so text in it wraps only when it has to. */
    fun Modifier.fillRemainingWidth(): Modifier
}

/** A cover beside its title's facts where they fit, and the title's genres on as many lines as they need. */
@FormFactorPreviews
@Composable
internal fun WrappingRowPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.padding(AniKansoTheme.spacing.medium),
                verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
            ) {
                WrappingRow {
                    Box(
                        Modifier
                            .width(AniKansoTheme.sizes.posterWidth)
                            .aspectRatio(PREVIEW_COVER_RATIO)
                            .clip(RoundedCornerShape(AniKansoTheme.sizes.coverCorner))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    )
                    LabeledValues(
                        persistentListOf(
                            LabeledValue("Format", "TV"),
                            LabeledValue("Episodes", "28"),
                            LabeledValue("Season", "Fall 2023", onClick = {}),
                            LabeledValue("Source", "Manga"),
                            LabeledValue(
                                "Producers",
                                listOf("Harbour Pictures", "Lamplight Music", "Seven Tides")
                                    .map { ValuePart(it, onClick = {}) }.toImmutableList(),
                            ),
                        ),
                        modifier = Modifier.fillRemainingWidth(),
                    )
                }
                WrappingRow(spacing = AniKansoTheme.spacing.small) {
                    PreviewGenres.forEach { genre -> SuggestionChip(onClick = {}, label = { Text(genre) }) }
                }
            }
        }
    }
}

private val PreviewGenres =
    listOf("Adventure", "Drama", "Fantasy", "Mystery", "Psychological", "Slice of Life", "Supernatural")

/** A cover's width over its height. */
private const val PREVIEW_COVER_RATIO = 2f / 3f

private class WrappingRowScopeImpl(private val flexBox: FlexBoxScope) : WrappingRowScope {
    override fun Modifier.fillRemainingWidth(): Modifier = with(flexBox) { flex { grow(1f) } }
}
