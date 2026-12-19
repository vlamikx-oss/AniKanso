// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 13, Design language). Throwaway. What the three variants share: the settled structure
// (Library's tabs, Discover's rows, Media details' sections) with a per-variant style for how it is drawn.

package dev.vlamikx.anikanso.app.desktop.prototype

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// --- Library -------------------------------------------------------------------------------------------------------

/** A Library tab: a status, or a Custom list. */
data class LibraryTab(val label: String, val count: Int, val entries: List<Entry>, val customList: Boolean, val status: EntryStatus? = null)

fun libraryTabs(ui: Ui, type: MediaType): List<LibraryTab> {
    val entries = ui.catalogue.library.filter { it.media.type == type }.map(ui::live)
    val byStatus = EntryStatus.entries.mapNotNull { status ->
        val list = entries.filter { it.status == status }.sortedByDescending { it.updatedAt }
        if (list.isEmpty()) null else LibraryTab(status.label(type), list.size, list, customList = false, status = status)
    }
    val lists = entries.flatMap { it.customLists }.distinct().map { name ->
        val list = entries.filter { name in it.customLists }
        LibraryTab(name, list.size, list, customList = true)
    }
    return byStatus + lists
}

// --- Discover ------------------------------------------------------------------------------------------------------

data class DiscoverRow(val title: String, val media: List<Media>, val ranked: Boolean)

fun discoverRows(c: Catalogue, type: MediaType): List<DiscoverRow> = when (type) {
    MediaType.Anime -> listOf(
        DiscoverRow("Trending now", c.airing, ranked = false),
        DiscoverRow("Popular this season", c.airing.sortedByDescending { it.averageScore ?: 0 }, ranked = false),
        DiscoverRow("All-time popular", c.anime, ranked = false),
        DiscoverRow("Top 100", c.animeTop, ranked = true),
    )
    MediaType.Manga -> listOf(
        DiscoverRow("Trending now", c.manga, ranked = false),
        DiscoverRow("All-time popular", c.manga.sortedByDescending { it.popularity }, ranked = false),
        DiscoverRow("Top 100", c.mangaTop, ranked = true),
    )
}

// --- Login card (round two draws it fully) -------------------------------------------------------------------------

@Composable
fun LoginCard(title: String, body: String, secondary: String?, onSecondary: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = {}) { Text("Log in with AniList") }
        if (secondary != null) OutlinedButton(onClick = onSecondary) { Text(secondary) }
    }
}

// --- Media details' sections -----------------------------------------------------------------------------------------

/** How a variant draws the sections below its hero. */
class SectionStyle(
    val header: @Composable (title: String, seeAll: Boolean) -> Unit,
    val container: @Composable (content: @Composable () -> Unit) -> Unit,
    val chip: @Composable (text: String, emphasized: Boolean) -> Unit,
    val characterShape: Shape,
    val posterShape: Shape,
    val barCorner: Dp,
    val barWidth: Float,
    val horizontalPadding: Dp = 16.dp,
)

/** The stat strip's values: "Ep 7 in 2d 4h", Score, Mean score, Popularity, Favourites. */
fun statItems(m: Media): List<Pair<String, String>> = listOfNotNull(
    m.nextAiringText()?.let { it to "Next" },
    m.averageScore?.let { "$it%" to "Score" },
    m.meanScore?.let { "$it%" to "Mean score" },
    compactCount(m.popularity) to "Popularity",
    compactCount(m.favourites) to "Favourites",
)

@Composable
fun DetailsSections(media: Media, details: MediaDetails?, style: SectionStyle, ui: Ui) {
    val pad = style.horizontalPadding
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        // Synopsis, five lines with More, then the genres and the trailer.
        style.container {
            var expanded by remember(media.id) { mutableStateOf(false) }
            Column(Modifier.padding(horizontal = pad), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    media.description,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = if (expanded) Int.MAX_VALUE else 5,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (expanded) "Less" else "More",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clip(CircleShape).clickable { expanded = !expanded }.padding(vertical = 4.dp),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    media.genres.forEach { style.chip(it, false) }
                }
                details?.trailerThumbnail?.let { thumb ->
                    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(style.posterShape)) {
                        Cover(thumb, media.color, style.posterShape, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                        Box(
                            Modifier.align(Alignment.Center).size(56.dp).clip(CircleShape).background(Color(0xCC000000)),
                            contentAlignment = Alignment.Center,
                        ) { Text("▶", color = Color.White, style = MaterialTheme.typography.titleLarge) }
                    }
                }
            }
        }
        // Info rows.
        style.container {
            Column(Modifier.padding(horizontal = pad)) {
                style.header("Info", false)
                Spacer(Modifier.height(8.dp))
                val rows = listOfNotNull(
                    "Format" to formatLabel(media.format),
                    media.lengthText()?.let { (if (media.type == MediaType.Anime) "Episodes" else "Chapters") to it },
                    media.duration?.let { "Duration" to "$it min per episode" },
                    "Status" to media.releasingLabel(),
                    details?.startDate?.let { "Start date" to it },
                    details?.endDate?.let { "End date" to it },
                    media.season?.let { s -> "Season" to "${s.lowercase().replaceFirstChar { it.uppercase() }} ${media.seasonYear ?: ""}" },
                    media.studio?.let { "Studio" to it },
                    media.source?.let { "Source" to it.lowercase().replace('_', ' ').replaceFirstChar { c -> c.uppercase() } },
                    media.native?.let { "Native title" to it },
                    media.english?.let { "English title" to it },
                )
                rows.forEach { (k, v) ->
                    Row(Modifier.padding(vertical = 5.dp)) {
                        Text(k, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(120.dp))
                        Text(v, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(10.dp))
                val shown = media.tags.filter { !it.spoiler }
                val spoilers = media.tags.count { it.spoiler }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    shown.take(6).forEach { style.chip("${it.name} · ${it.rank}%", false) }
                    if (shown.size > 6) style.chip("More", true)
                    if (spoilers > 0) style.chip("Show $spoilers spoiler tags", true)
                }
            }
        }
        if (details == null) {
            style.container {
                Column(Modifier.padding(horizontal = pad), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    style.header("Characters", true)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        repeat(4) {
                            Box(Modifier.width(96.dp).height(150.dp).clip(style.characterShape).background(MaterialTheme.colorScheme.surfaceContainerHighest))
                        }
                    }
                    Text(
                        "Placeholders while the sections load. In the prototype only the three heroes in the strip carry them.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            return@Column
        }
        // Characters, each with one voice actor.
        style.container {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.padding(horizontal = pad)) { style.header("Characters", true) }
                LazyRow(contentPadding = PaddingValues(horizontal = pad), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(details.characters.take(15)) { edge ->
                        Column(Modifier.width(104.dp)) {
                            Cover(edge.character.image, media.color, style.characterShape, Modifier.width(104.dp).aspectRatio(0.75f))
                            Text(edge.character.name, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                            Text(roleLabel(edge.role), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            edge.voiceActor?.let { va ->
                                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Cover(va.image, null, CircleShape, Modifier.size(22.dp))
                                    Text(va.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp))
                                }
                            }
                        }
                    }
                    item { SeeAllTile(style, Modifier.width(104.dp).aspectRatio(0.75f)) }
                }
            }
        }
        // Staff, each with a role.
        style.container {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.padding(horizontal = pad)) { style.header("Staff", true) }
                LazyRow(contentPadding = PaddingValues(horizontal = pad), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(details.staff.take(15)) { edge ->
                        Column(Modifier.width(96.dp)) {
                            Cover(edge.staff.image, null, style.characterShape, Modifier.width(96.dp).aspectRatio(0.75f))
                            Text(edge.staff.name, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                            Text(edge.role, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    item { SeeAllTile(style, Modifier.width(96.dp).aspectRatio(0.75f)) }
                }
            }
        }
        // Relations: a poster with its type.
        if (details.relations.isNotEmpty()) {
            style.container {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.padding(horizontal = pad)) { style.header("Relations", details.relations.size > 15) }
                    LazyRow(contentPadding = PaddingValues(horizontal = pad), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(details.relations.take(15)) { r ->
                            Column(Modifier.width(108.dp)) {
                                Text(relationLabel(r.type), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Cover(r.cover, r.color, style.posterShape, Modifier.padding(top = 4.dp).width(108.dp).aspectRatio(2f / 3f))
                                Text(r.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                                Text(formatLabel(r.format), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        // Stats: ranking chips and the score distribution, as Profile's vertical bars.
        style.container {
            Column(Modifier.padding(horizontal = pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                style.header("Stats", false)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    details.rankings.take(4).forEach { style.chip(rankingLabel(it), false) }
                }
                ScoreBars(details.scoreDistribution, style)
            }
        }
        Spacer(Modifier.height(96.dp))
    }
}

@Composable
fun SeeAllTile(style: SectionStyle, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(style.posterShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Text("See all", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun ScoreBars(distribution: List<Pair<Int, Int>>, style: SectionStyle) {
    if (distribution.isEmpty()) return
    val max = distribution.maxOf { it.second }.coerceAtLeast(1)
    val bar = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Column {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val slot = size.width / distribution.size
            val w = slot * style.barWidth
            distribution.forEachIndexed { i, (_, amount) ->
                val h = size.height * amount / max
                val x = i * slot + (slot - w) / 2
                drawRoundRect(track, Offset(x, 0f), Size(w, size.height), CornerRadius(style.barCorner.toPx()))
                drawRoundRect(bar.copy(alpha = 0.45f + 0.55f * i / distribution.size), Offset(x, size.height - h), Size(w, h), CornerRadius(style.barCorner.toPx()))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            distribution.forEach { (score, _) ->
                Text("${score / 10}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}
