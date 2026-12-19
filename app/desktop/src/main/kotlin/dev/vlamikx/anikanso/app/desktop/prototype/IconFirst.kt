// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 24, round two, owner's direction 2026-12-19). Throwaway. Icon-first, always with hints:
// every icon-only control has a plain tooltip (hover on the desktop, long-press on Android) that is also its
// screen-reader label. Material Rounded icons, outlined when idle and filled when on. The strip's "Icon-first" toggle
// compares with round two as first drawn.

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.vlamikx.anikanso.app.desktop.prototype

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.Reviews
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.StackedLineChart
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Timelapse
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Reviews
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.StackedLineChart
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timelapse
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

// --- Hints ---------------------------------------------------------------------------------------------------------------

/** A plain tooltip around [content]: hover on the desktop, long-press on Android. */
@Composable
fun Hint(text: String, content: @Composable () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(text.faceWords()) } },
        state = rememberTooltipState(),
    ) { content() }
}

/** An icon whose meaning is its tooltip and its screen-reader label. */
@Composable
fun HintIcon(icon: ImageVector, hint: String, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant, size: Dp = 16.dp) {
    Hint(hint) { Icon(icon, hint, Modifier.size(size), tint = tint) }
}

/** An icon button with a tooltip naming it. */
@Composable
fun HintIconButton(icon: ImageVector, hint: String, enabled: Boolean = true, onClick: () -> Unit) {
    Hint(hint) { IconButton(onClick = onClick, enabled = enabled) { Icon(icon, hint) } }
}

/** A small icon and a value, read as one: "★ 8.5" with the tooltip "Your score: 8.5". */
@Composable
fun IconValue(icon: ImageVector, value: String, hint: String, style: TextStyle = MaterialTheme.typography.labelLarge, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant, iconSize: Dp = 16.dp) {
    Hint(hint) {
        Row(Modifier.semantics(mergeDescendants = true) { contentDescription = hint.faceWords() }, verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(iconSize), tint = tint)
            ScoreText(value, style = style, modifier = Modifier.padding(start = 4.dp), maxLines = 1)
        }
    }
}

// --- The icon vocabulary: one meaning per icon, across the app ----------------------------------------------------------

/** An icon in its two states: outlined when idle, filled when on. */
class IconPair(val off: ImageVector, val on: ImageVector) {
    fun of(selected: Boolean) = if (selected) on else off
}

object AppIcons {
    val Episodes = IconPair(Icons.Outlined.SmartDisplay, Icons.Rounded.SmartDisplay)
    val Chapters = IconPair(Icons.AutoMirrored.Outlined.MenuBook, Icons.AutoMirrored.Rounded.MenuBook)
    val Volumes = IconPair(Icons.AutoMirrored.Outlined.LibraryBooks, Icons.AutoMirrored.Rounded.LibraryBooks)
    val Score = IconPair(Icons.Outlined.StarOutline, Icons.Rounded.Star)
    /** AniList's average score: ★ marks only the Viewer's own score. */
    val AverageScore = IconPair(Icons.Outlined.Reviews, Icons.Rounded.Reviews)
    val MeanScore = IconPair(Icons.Outlined.Insights, Icons.Rounded.Insights)
    val Popularity = IconPair(Icons.Outlined.Group, Icons.Rounded.Group)
    val Favourites = IconPair(Icons.Outlined.FavoriteBorder, Icons.Rounded.Favorite)
    val NextEpisode = IconPair(Icons.Outlined.Schedule, Icons.Rounded.Schedule)
    val Titles = IconPair(Icons.Outlined.CollectionsBookmark, Icons.Rounded.CollectionsBookmark)
    val TimeWatched = IconPair(Icons.Outlined.Timelapse, Icons.Rounded.Timelapse)
    val Deviation = IconPair(Icons.Outlined.StackedLineChart, Icons.Rounded.StackedLineChart)
    val Rewatches = IconPair(Icons.Outlined.Replay, Icons.Rounded.Replay)
    val Started = IconPair(Icons.Outlined.CalendarToday, Icons.Rounded.CalendarToday)
    val Completed = IconPair(Icons.Outlined.EventAvailable, Icons.Rounded.EventAvailable)
    val Notes = IconPair(Icons.Outlined.EditNote, Icons.Rounded.EditNote)
    val CustomLists = IconPair(Icons.Outlined.Checklist, Icons.Rounded.Checklist)
    val Hidden = IconPair(Icons.Outlined.VisibilityOff, Icons.Rounded.VisibilityOff)
    val Private = IconPair(Icons.Outlined.Lock, Icons.Rounded.Lock)
    val CaughtUp = Icons.Rounded.DoneAll

    fun status(s: EntryStatus): IconPair = when (s) {
        EntryStatus.Current -> IconPair(Icons.Outlined.PlayCircle, Icons.Rounded.PlayCircle)
        EntryStatus.Repeating -> Rewatches
        EntryStatus.Planning -> IconPair(Icons.Outlined.BookmarkBorder, Icons.Rounded.Bookmark)
        EntryStatus.Completed -> IconPair(Icons.Outlined.CheckCircle, Icons.Rounded.CheckCircle)
        EntryStatus.Paused -> IconPair(Icons.Outlined.PauseCircle, Icons.Rounded.PauseCircle)
        EntryStatus.Dropped -> IconPair(Icons.Outlined.StopCircle, Icons.Rounded.StopCircle)
    }

    fun progress(type: MediaType): IconPair = if (type == MediaType.Anime) Episodes else Chapters
}

/** "Episode 9 of 12", "Chapter 34", the hint for a progress value. */
fun Entry.progressHint(): String {
    val unit = if (media.type == MediaType.Anime) "Episode" else "Chapter"
    return media.total?.let { "$unit $progress of $it" } ?: "$unit $progress"
}

/** The score in the Viewer's format, with its hint. */
fun Entry.scoreShown(): String? = score?.let { scoreIn((it * 10).toInt(), Proto.scoreFormat) }

// --- The icon-first list row (Standard and Compact) -------------------------------------------------------------------

@Composable
fun IconFirstMarks(e: Entry, showStatus: Boolean, original: Entry) {
    val cs = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (e.newCount > 0) {
            Hint("${e.newCount} new ${if (e.newCount == 1) "episode" else "episodes"} aired") {
                Surface(shape = CircleShape, color = cs.primary) {
                    Text("${e.newCount} new", style = MaterialTheme.typography.labelSmall, color = cs.onPrimary, modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp))
                }
            }
        }
        if (showStatus || e.status != original.status) {
            HintIcon(AppIcons.status(e.status).on, e.status.label(e.media.type), tint = cs.secondary)
        } else if (e.status == EntryStatus.Repeating) {
            HintIcon(AppIcons.Rewatches.on, e.status.label(e.media.type), tint = cs.secondary)
        }
        if (e.caughtUp && e.status == EntryStatus.Current && !showStatus) HintIcon(AppIcons.CaughtUp, "Caught up", tint = cs.tertiary)
    }
}

@Composable
fun IconFirstEntryItem(entry: Entry, ui: Ui, showStatus: Boolean) {
    val e = ui.live(entry)
    val cs = MaterialTheme.colorScheme
    val t = LocalTokens.current
    val canPlusOne = e.status == EntryStatus.Current || e.status == EntryStatus.Repeating || entry.status == EntryStatus.Current
    val progressIcon = AppIcons.progress(e.media.type).off
    val plusHint = if (e.media.type == MediaType.Anime) "Watched episode ${e.progress + 1}" else "Read chapter ${e.progress + 1}"
    if (ui.layout == ListLayout.Standard) {
        Surface(onClick = { ui.open(e.media) }, shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Cover(e.media.coverLarge, e.media.color, RoundedCornerShape(t.coverCorner), Modifier.size(72.dp, 104.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(e.media.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(formatLabel(e.media.format), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                        val next = e.media.nextEpisode
                        val at = e.media.airingAt
                        if (next != null && at != null) {
                            IconValue(AppIcons.NextEpisode.off, countdown(at - nowSeconds()), "Episode $next airs in ${countdown(at - nowSeconds())}", MaterialTheme.typography.labelMedium)
                        }
                        IconFirstMarks(e, showStatus, entry)
                    }
                    Spacer(Modifier.height(2.dp))
                    e.progressFraction?.let { f ->
                        LinearProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth().height(6.dp), strokeCap = StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {})
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconValue(progressIcon, e.progressShort(), e.progressHint(), tint = cs.onSurface)
                        Spacer(Modifier.weight(1f))
                        e.score?.let { ScoreValue((it * 10).roundToInt()) }
                    }
                }
                if (canPlusOne) {
                    Spacer(Modifier.width(12.dp))
                    Hint(plusHint) {
                        FilledTonalButton(onClick = { ui.plusOne(entry) }, enabled = e.canIncrement, contentPadding = PaddingValues(horizontal = 14.dp)) { Text("+1") }
                    }
                }
            }
        }
    } else {
        Surface(onClick = { ui.open(e.media) }, color = Color.Transparent) {
            Row(Modifier.padding(vertical = 6.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                Cover(e.media.coverMedium, e.media.color, RoundedCornerShape(8.dp), Modifier.size(40.dp, 56.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(e.media.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconValue(progressIcon, e.progressShort(), e.progressHint(), MaterialTheme.typography.bodySmall)
                        e.score?.let { ScoreValue((it * 10).roundToInt(), MaterialTheme.typography.bodySmall, MaterialTheme.colorScheme.onSurfaceVariant) }
                        IconFirstMarks(e, showStatus, entry)
                    }
                }
                if (canPlusOne) Hint(plusHint) { TextButton(onClick = { ui.plusOne(entry) }, enabled = e.canIncrement) { Text("+1") } }
            }
        }
    }
}

// --- Library's status tab: icon and count, the word on the selected one ------------------------------------------------

@Composable
fun IconFirstTab(tab: LibraryTab, status: EntryStatus?, type: MediaType, selected: Boolean) {
    val cs = MaterialTheme.colorScheme
    if (status == null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tab.label)
            Text(" ${tab.count}", color = cs.onSurfaceVariant)
        }
        return
    }
    Hint("${status.label(type)} · ${tab.count}") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(AppIcons.status(status).of(selected), null, Modifier.size(20.dp))
            if (selected) Text(status.label(type), modifier = Modifier.padding(start = 6.dp))
            Text(" ${tab.count}", color = if (selected) cs.primary else cs.onSurfaceVariant, modifier = Modifier.padding(start = if (selected) 0.dp else 4.dp))
        }
    }
}

// --- A stat tile: icon and value, the caption in the tooltip -------------------------------------------------------------

/** A stat tile; with no [icon] the value carries its own sign, such as "± 12.4". */
@Composable
fun IconStatTile(icon: ImageVector?, value: String, hint: String) {
    val cs = MaterialTheme.colorScheme
    Hint(hint) {
        Surface(shape = MaterialTheme.shapes.medium, color = cs.surfaceContainerHigh, modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "$hint: $value" }) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) Icon(icon, null, Modifier.size(20.dp), tint = cs.primary)
                ScoreText(value, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = if (icon != null) 8.dp else 0.dp))
            }
        }
    }
}

/** Media details' stat strip, icon-first. */
fun iconStats(m: Media): List<Triple<ImageVector, String, String>> = listOfNotNull(
    m.nextEpisode?.let { ep -> m.airingAt?.let { Triple(AppIcons.NextEpisode.on, "$ep · ${countdown(it - nowSeconds())}", "Episode $ep airs in ${countdown(it - nowSeconds())}") } },
    m.averageScore?.let { Triple(AppIcons.AverageScore.on, "$it%", "Average score") },
    m.meanScore?.let { Triple(AppIcons.MeanScore.on, "$it%", "Mean score") },
    Triple(AppIcons.Popularity.on, compactCount(m.popularity), "Popularity: in ${compactCount(m.popularity)} Libraries"),
    Triple(AppIcons.Favourites.on, compactCount(m.favourites), "Favourites"),
)

/** The open area beside a value: keeps a tooltip target the size of a touch target. */
@Composable
fun TouchBox(content: @Composable () -> Unit) {
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { content() }
}
