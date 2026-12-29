// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme

/**
 * An icon and its [value], such as the episodes icon and "9 / 12", which [hint] says in words: "Episode 9 of 12".
 *
 * The icon is outlined and quiet, or [filled] in the primary colour where the value stands out, as the Viewer's score
 * does. It is as tall as a line of [textStyle], whose line height is in sp as Material's are, so it grows with
 * the font size the user picked.
 */
@Composable
fun IconValue(
    icon: AppIcons,
    value: String,
    hint: String,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    textStyle: TextStyle = MaterialTheme.typography.labelLarge,
) {
    Hint(hint, modifier) { IconAndValue(icon, filled, textStyle) { Text(value) } }
}

/** The same with a [value] that draws itself, such as one that moves as it changes. */
@Composable
fun IconValue(icon: AppIcons, hint: String, modifier: Modifier = Modifier, value: @Composable () -> Unit) {
    Hint(hint, modifier) {
        IconAndValue(icon, filled = false, MaterialTheme.typography.labelLarge, value = value)
    }
}

/**
 * A headline number in a tonal tile, such as a title's average score, which [hint] says in words. Its icon is filled,
 * as an [IconValue] that stands out is; it isn't a control, so that says nothing about a state.
 */
@Composable
fun StatTile(icon: AppIcons, value: String, hint: String, modifier: Modifier = Modifier) {
    StatTile(icon, hint, modifier) { Text(value) }
}

/** The same with a [value] that draws itself, such as a smiley. A number that no icon stands for has none. */
@Composable
fun StatTile(icon: AppIcons?, hint: String, modifier: Modifier = Modifier, value: @Composable () -> Unit) {
    Hint(hint, modifier) {
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            IconAndValue(
                icon = icon,
                filled = true,
                textStyle = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = TileHorizontalPadding, vertical = TileVerticalPadding),
                value = value,
            )
        }
    }
}

@Composable
private fun IconAndValue(
    icon: AppIcons?,
    filled: Boolean,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
    value: @Composable () -> Unit,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.extraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            val colors = MaterialTheme.colorScheme
            Icon(
                painter = icon.painter(filled),
                contentDescription = null,
                modifier = Modifier.size(with(LocalDensity.current) { textStyle.lineHeight.toDp() }),
                tint = if (filled) colors.primary else colors.onSurfaceVariant,
            )
        }
        ProvideTextStyle(textStyle) { value() }
    }
}

private val TileHorizontalPadding = 12.dp
private val TileVerticalPadding = 10.dp

@FormFactorPreviews
@Composable
internal fun IconValuePreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.padding(AniKansoTheme.spacing.medium),
                verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
            ) {
                IconValue(AppIcons.Episodes, value = "9 / 12", hint = "Episode 9 of 12")
                IconValue(AppIcons.Chapters, value = "34 / 120", hint = "Chapter 34 of 120")
                IconValue(AppIcons.Airing, value = "2d 4h", hint = "Episode 7 airs in 2d 4h")
                IconValue(AppIcons.OwnScore, value = "8.5", hint = "Your score: 8.5", filled = true)
                IconValue(
                    icon = AppIcons.OwnScore,
                    value = "3",
                    hint = "Your score: 3 of 5 stars",
                    filled = true,
                    textStyle = MaterialTheme.typography.headlineSmall,
                )
            }
        }
    }
}

@FormFactorPreviews
@Composable
internal fun StatTilePreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            WrappingRow(Modifier.padding(AniKansoTheme.spacing.medium), spacing = AniKansoTheme.spacing.small) {
                StatTile(AppIcons.AverageScore, value = "85%", hint = "Average score: 85%")
                StatTile(AppIcons.MeanScore, value = "84%", hint = "Mean score: 84%")
                StatTile(AppIcons.Popularity, value = "125k", hint = "Popularity: 125k")
                StatTile(AppIcons.Favourite, value = "3.6k", hint = "Favourites: 3.6k")
                StatTile(icon = null, hint = "Standard deviation: 1.4") { Text("± 1.4") }
            }
        }
    }
}
