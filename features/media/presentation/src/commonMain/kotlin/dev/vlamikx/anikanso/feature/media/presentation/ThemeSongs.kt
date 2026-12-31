// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.ExpandButton
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.Appearing
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.ui.media.joinedByDots
import dev.vlamikx.anikanso.core.ui.withoutMargins
import dev.vlamikx.anikanso.feature.media.domain.ThemeSong
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.open_theme_song
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.show_all_theme_songs
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.show_fewer_theme_songs
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.theme_song_episode
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.theme_song_episodes
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.theme_songs
import org.jetbrains.compose.resources.stringResource

/**
 * The openings and then the endings, each a link to its page on AnimeThemes.moe: the first [SONGS_AT_FIRST], or all.
 * Those that give something away keep their places among them, but only show once someone wants them, in a colour of
 * their own.
 */
@Composable
internal fun ThemeSongsCard(
    songs: List<ThemeSong>,
    unfolded: Unfolded,
    onEvent: (MediaEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val wanted = songs.filter { !it.isSpoiler || unfolded.spoilerThemeSongs }
    val shown = (if (unfolded.allThemeSongs) wanted else wanted.take(SONGS_AT_FIRST)).toSet()
    val slugWidth = widestSlug(songs)
    SectionCard(
        modifier = modifier,
        title = stringResource(Res.string.theme_songs),
        action = {
            if (songs.any { it.isSpoiler }) {
                SpoilerToggle(
                    isShown = unfolded.spoilerThemeSongs,
                    onToggle = { onEvent(MediaEvent.SpoilerThemeSongsToggled) },
                )
            }
        },
        isExpanded = unfolded.allThemeSongs,
    ) {
        Column {
            songs.forEach { song ->
                Appearing(visible = song in shown) {
                    ThemeSongRow(song, slugWidth, onClick = { onEvent(MediaEvent.LinkClicked(song.url)) })
                }
            }
            Appearing(visible = wanted.size > SONGS_AT_FIRST) {
                ExpandButton(
                    label = stringResource(
                        if (unfolded.allThemeSongs) {
                            Res.string.show_fewer_theme_songs
                        } else {
                            Res.string.show_all_theme_songs
                        },
                    ),
                    isExpanded = unfolded.allThemeSongs,
                    onToggle = { onEvent(MediaEvent.AllThemeSongsToggled) },
                    showsLabel = false,
                )
            }
        }
    }
}

/** Such as "OP1", and beside it "Tank!" over "The Seatbelts · eps 1–25". A screen reader hears it as one. */
@Composable
private fun ThemeSongRow(song: ThemeSong, slugWidth: Dp, onClick: () -> Unit) {
    val margin = AniKansoTheme.spacing.medium
    val colors = MaterialTheme.colorScheme
    val details = listOfNotNull(
        song.performers.joinToString().ifEmpty { null },
        song.episodes?.let { episodesText(it) },
    ).joinedByDots()
    Row(
        modifier = Modifier
            // What shows a press reaches the edges of the card.
            .withoutMargins(margin)
            .fillMaxWidth()
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(
                onClickLabel = stringResource(Res.string.open_theme_song),
                role = Role.Button,
                onClick = onClick,
            )
            .heightIn(min = LocalMinimumInteractiveComponentSize.current)
            .padding(horizontal = margin, vertical = AniKansoTheme.spacing.small),
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            song.slug,
            modifier = Modifier.width(slugWidth),
            color = if (song.isSpoiler) colors.tertiary else colors.primary,
            style = slugStyle,
        )
        Column(Modifier.weight(1f)) {
            song.title?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            if (details.isNotEmpty()) {
                Text(details, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Icon(
            AppIcons.OpenInBrowser.painter(),
            contentDescription = null,
            modifier = Modifier.size(LinkIconSize),
            tint = colors.onSurfaceVariant,
        )
    }
}

private val slugStyle: TextStyle
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.typography.labelLarge

/**
 * What the widest number of [songs] takes, so that the titles start below each other and stay there as the list unfolds.
 * One that is wider than [MaxSlugWidth], such as "OP1-EN4Kids" in a large font, wraps and leaves room for the title.
 */
@Composable
private fun widestSlug(songs: List<ThemeSong>): Dp {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    val style = slugStyle
    return remember(songs, measurer, density, style) {
        val widest = songs.maxOfOrNull { measurer.measure(it.slug, style).size.width } ?: 0
        with(density) { widest.toDp() }.coerceIn(MinSlugWidth, MaxSlugWidth)
    }
}

/** Such as "ep 13" and "eps 1–12, 14". */
@Composable
private fun episodesText(episodes: String): String = stringResource(
    if (episodes.all { it.isDigit() }) Res.string.theme_song_episode else Res.string.theme_song_episodes,
    episodes,
)

private val MinSlugWidth = 40.dp
private val MaxSlugWidth = 120.dp

private val LinkIconSize = 18.dp

private const val SONGS_AT_FIRST = 6
