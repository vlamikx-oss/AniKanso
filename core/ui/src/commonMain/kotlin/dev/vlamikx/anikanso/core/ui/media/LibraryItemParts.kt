// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.component.CoverImage
import dev.vlamikx.anikanso.core.designsystem.component.Hint
import dev.vlamikx.anikanso.core.designsystem.component.IconValue
import dev.vlamikx.anikanso.core.designsystem.component.StoredImage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.Counting
import dev.vlamikx.anikanso.core.designsystem.motion.CoverFlight
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.progressTotal
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.caught_up
import dev.vlamikx.anikanso.core.resources.generated.resources.chapter_number
import dev.vlamikx.anikanso.core.resources.generated.resources.chapter_of_total
import dev.vlamikx.anikanso.core.resources.generated.resources.episode_airs_in
import dev.vlamikx.anikanso.core.resources.generated.resources.episode_number
import dev.vlamikx.anikanso.core.resources.generated.resources.episode_of_total
import dev.vlamikx.anikanso.core.resources.generated.resources.new_episodes
import dev.vlamikx.anikanso.core.resources.generated.resources.plus_one
import dev.vlamikx.anikanso.core.resources.generated.resources.progress_of_total
import dev.vlamikx.anikanso.core.resources.generated.resources.read_chapter
import dev.vlamikx.anikanso.core.resources.generated.resources.watched_episode
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration
import kotlin.time.Instant

// What a Standard, a Compact and a Block item are made of.

/** The cover of [media], blurred by the rules of [CoverImage]. The title beside it names it, so it stays silent. */
@Composable
fun MediaCover(media: MediaCard, modifier: Modifier = Modifier, flight: CoverFlight? = null) {
    CoverImage(
        image = media.cover(),
        contentDescription = null,
        modifier = modifier,
        flight = flight,
    )
}

/** The cover of this media, as [CoverImage] draws it. */
fun MediaCard.cover(): StoredImage =
    StoredImage.cover(cover.medium, cover.large, cover.extraLarge, coverColor(), isAdult)

/** The main colour of this media's cover, from AniList's `#rrggbb`, or null when it's missing or something else. */
fun MediaCard.coverColor(): Color? {
    val rgb = cover.color?.removePrefix("#")?.takeIf { it.length == RGB_DIGITS }?.toIntOrNull(radix = 16) ?: return null
    return Color(OPAQUE or rgb)
}

private const val RGB_DIGITS = 6
private const val OPAQUE = 0xFF shl 24

/** An icon that says it all, as tall as the icon of an [IconValue]. [hint] names it. */
@Composable
internal fun HintedIcon(icon: AppIcons, hint: String, tint: Color, modifier: Modifier = Modifier) {
    Hint(hint, modifier) {
        val size = with(LocalDensity.current) { MaterialTheme.typography.labelLarge.lineHeight.toDp() }
        Icon(icon.painter(), contentDescription = null, modifier = Modifier.size(size), tint = tint)
    }
}

/**
 * The episodes or chapters done, such as "9 / 12", or "34" while no total is known. Where it is [counting], the number
 * moves as it changes.
 */
@Composable
internal fun Progress(item: LibraryItem, counting: Boolean = false) {
    val total = item.media.progressTotal
    val progress = item.progress
    val isAnime = item.media.type == MediaType.ANIME
    IconValue(
        icon = if (isAnime) AppIcons.Episodes else AppIcons.Chapters,
        hint = when {
            total == null ->
                stringResource(if (isAnime) Res.string.episode_number else Res.string.chapter_number, progress)

            else -> stringResource(
                if (isAnime) Res.string.episode_of_total else Res.string.chapter_of_total,
                progress,
                total,
            )
        },
    ) {
        if (counting) Counting(progress) { ProgressText(it, total) } else ProgressText(progress, total)
    }
}

@Composable
private fun ProgressText(progress: Int, total: Int?) {
    Text(if (total == null) "$progress" else stringResource(Res.string.progress_of_total, progress, total))
}

/** How long until the next episode airs, unless it's unknown or has just aired. */
@Composable
internal fun Countdown(item: LibraryItem, now: Instant) {
    val next = item.nextEpisode ?: return
    val left = next.airingAt - now
    if (left <= Duration.ZERO) return
    val text = countdownText(left)
    IconValue(AppIcons.Airing, value = text, hint = stringResource(Res.string.episode_airs_in, next.episode, text))
}

/** What stands out about the entry: Rewatching, or its status where the row shows it, Caught up, and "2 new". */
@Composable
internal fun Marks(item: LibraryItem) {
    val tint = MaterialTheme.colorScheme.tertiary
    if (item.showStatus || item.status == MediaListStatus.REPEATING) {
        HintedIcon(item.status.icon, stringResource(item.status.label(item.media.type)), tint)
    }
    if (item.isCaughtUp) HintedIcon(AppIcons.CaughtUp, stringResource(Res.string.caught_up), tint)
    if (item.newEpisodes > 0) NewEpisodesBadge(item.newEpisodes)
}

@Composable
private fun NewEpisodesBadge(count: Int) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
        Text(
            text = pluralStringResource(Res.plurals.new_episodes, count, count),
            modifier = Modifier.padding(horizontal = AniKansoTheme.spacing.small, vertical = 2.dp),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

/**
 * Names the +1 in [button], such as "Watched episode 10", and gives it its text.
 */
@Composable
internal fun PlusOne(item: LibraryItem, button: @Composable (label: Modifier, text: @Composable () -> Unit) -> Unit) {
    val hint = if (item.media.type == MediaType.ANIME) Res.string.watched_episode else Res.string.read_chapter
    ControlHint(stringResource(hint, item.progress + 1)) { label ->
        button(label) { Text(stringResource(Res.string.plus_one), Modifier.clearAndSetSemantics {}) }
    }
}
