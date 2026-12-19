// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 24, round two). Throwaway. Profile, Stats and Favourites in Shelf (Profile ticket 12).
// The Viewer, their stats and favourites are invented over the live titles; nothing is stored.

package dev.vlamikx.anikanso.app.desktop.prototype

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private const val ViewerName = "kanso_reader"

@Composable
fun ProfileScreens(ui: Ui, option: Int, part: Int) {
    var statsType by remember { mutableStateOf<MediaType?>(null) }
    when {
        part == 1 -> StatsScreen(ui, statsType ?: MediaType.Anime) { Proto.part[Screen.Profile] = 0 }
        part == 2 -> FavouritesScreen(ui, editing = false)
        part == 3 -> FavouritesScreen(ui, editing = true)
        else -> ProfileScreen(ui, option) { statsType = it; Proto.part[Screen.Profile] = 1 }
    }
}

// --- Profile ---------------------------------------------------------------------------------------------------------

@Composable
private fun ProfileScreen(ui: Ui, option: Int, openStats: (MediaType) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val t = LocalTokens.current
    val banner = ui.catalogue.heroes.firstOrNull()?.media?.banner
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = t.maxContentWidth).fillMaxWidth().verticalScroll(rememberScrollState())) {
            if (ui.guest) {
                ProfileTopBar(onBanner = false)
                LoginCardR2(
                    option = Proto.optionOf(Screen.Login), ui = ui,
                    title = "Your profile",
                    body = "Log in to see your stats and favourites from AniList.",
                    secondary = null,
                )
                return@Column
            }
            when (option) {
                0 -> {
                    // Banner hero: Media details' structure, the avatar over the banner's lower edge.
                    Box(Modifier.fillMaxWidth().height(232.dp)) {
                        Box(Modifier.fillMaxWidth().height(170.dp)) {
                            Cover(banner, cs.primary, RectangleShape, Modifier.fillMaxSize())
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to cs.background)))
                        }
                        ProfileTopBar(onBanner = true)
                        Row(Modifier.align(Alignment.BottomStart).padding(horizontal = 16.dp), verticalAlignment = Alignment.Bottom) {
                            Avatar(96)
                            Column(Modifier.padding(start = 16.dp, bottom = 8.dp)) {
                                Text(ViewerName, style = MaterialTheme.typography.headlineSmall)
                                Text("On AniList since 2019", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                }
                1 -> {
                    ProfileTopBar(onBanner = false)
                    Surface(shape = MaterialTheme.shapes.large, color = cs.surfaceContainer, modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth()) {
                        Box(Modifier.height(168.dp)) {
                            Cover(banner, cs.primary, RectangleShape, Modifier.fillMaxSize())
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.2f to Color.Transparent, 1f to Color(0xCC000000))))
                            Row(Modifier.align(Alignment.BottomStart).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Avatar(64)
                                Text(ViewerName, style = MaterialTheme.typography.titleLarge, color = Color.White, modifier = Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                }
                else -> {
                    ProfileTopBar(onBanner = false)
                    Surface(shape = MaterialTheme.shapes.large, color = cs.secondaryContainer, modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth()) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(72)
                            Column(Modifier.padding(start = 16.dp)) {
                                Text(ViewerName, style = MaterialTheme.typography.titleLarge, color = cs.onSecondaryContainer)
                                Text("No banner: the header is a tonal surface", style = MaterialTheme.typography.bodySmall, color = cs.onSecondaryContainer.copy(alpha = 0.75f))
                            }
                        }
                    }
                }
            }
            if (Proto.lapsed) {
                Spacer(Modifier.height(12.dp))
                LapsedBanner(Proto.optionOf(Screen.Login))
            }
            Spacer(Modifier.height(16.dp))
            val anime = remember(ui.catalogue) { viewerStats(ui.catalogue, MediaType.Anime) }
            val manga = remember(ui.catalogue) { viewerStats(ui.catalogue, MediaType.Manga) }
            when (option) {
                1 -> Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatsCard(anime, Modifier.weight(1f), compact = !ui.wide) { openStats(MediaType.Anime) }
                    StatsCard(manga, Modifier.weight(1f), compact = !ui.wide) { openStats(MediaType.Manga) }
                }
                2 -> Surface(shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth()) {
                    Column {
                        StatsHalf(anime) { openStats(MediaType.Anime) }
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = cs.outlineVariant)
                        StatsHalf(manga) { openStats(MediaType.Manga) }
                    }
                }
                else -> Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatsCard(anime, Modifier.fillMaxWidth(), compact = false) { openStats(MediaType.Anime) }
                    StatsCard(manga, Modifier.fillMaxWidth(), compact = false) { openStats(MediaType.Manga) }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Placeholder and empty states", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PlaceholderStatsCard(Modifier.weight(1f))
                Surface(shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, modifier = Modifier.weight(1f).height(108.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.Center) {
                        Text("Manga", style = MaterialTheme.typography.titleMedium)
                        Text("No manga in your Library yet", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            // The Favourites row.
            Surface(onClick = { Proto.part[Screen.Profile] = 2 }, shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth()) {
                Column(Modifier.padding(vertical = 16.dp)) {
                    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Favourites", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(favouriteMedia(ui.catalogue, MediaType.Anime).take(10)) { m ->
                            Cover(m.coverLarge, m.color, MaterialTheme.shapes.small, Modifier.size(72.dp, 104.dp).clickable { ui.open(m) })
                        }
                    }
                }
            }
            Spacer(Modifier.height(96.dp))
        }
    }
}

@Composable
private fun ProfileTopBar(onBanner: Boolean) {
    Row(Modifier.fillMaxWidth().height(64.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (!onBanner) Text("Profile", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
        if (onBanner) {
            ScrimIcon(Icons.Rounded.Settings, "Settings") {}
            Spacer(Modifier.width(8.dp))
            ScrimIcon(Icons.Rounded.MoreVert, "More") {}
            Spacer(Modifier.width(4.dp))
        } else {
            HintIconButton(Icons.Rounded.Settings, "Settings", onClick = {})
            HintIconButton(Icons.Rounded.MoreVert, "More", onClick = {})
        }
    }
}

@Composable
fun Avatar(size: Int) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(size.dp).shadow(6.dp, CircleShape).clip(CircleShape).background(cs.tertiaryContainer).border(3.dp, cs.background, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text("K", style = if (size > 80) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineSmall, color = cs.onTertiaryContainer)
    }
}

data class ViewerStats(
    val type: MediaType,
    val titles: Int,
    val episodesOrChapters: Int,
    /** Days watched, or volumes read. */
    val daysOrVolumes: Double,
    val mean: Double,
    val deviation: Double,
    val entries: List<Entry>,
)

fun viewerStats(c: Catalogue, type: MediaType): ViewerStats {
    val list = c.library.filter { it.media.type == type }
    val scores = list.mapNotNull { it.score?.times(10) }
    val mean = if (scores.isEmpty()) 0.0 else scores.average()
    val dev = if (scores.size < 2) 0.0 else kotlin.math.sqrt(scores.sumOf { (it - mean) * (it - mean) } / scores.size)
    val units = list.sumOf { it.progress }
    val days = if (type == MediaType.Anime) list.sumOf { it.progress * (it.media.duration ?: 24) } / 1440.0 else units / 9.0
    return ViewerStats(type, list.size, units, days, mean, dev, list)
}

@Composable
private fun StatsCard(s: ViewerStats, modifier: Modifier, compact: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, modifier = modifier) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.type.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
            val values = statsTriple(s)
            if (Proto.iconFirst) {
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    statsIcons(s).forEach { (icon, v, h) -> IconValue(icon, v, h, MaterialTheme.typography.titleLarge, cs.primary, 20.dp) }
                }
            } else if (compact) {
                values.forEach { (v, l) ->
                    Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.Bottom) {
                        ScoreText(v, style = MaterialTheme.typography.titleMedium, color = cs.primary)
                        Text(l, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp, bottom = 2.dp))
                    }
                }
            } else {
                Row {
                    values.forEach { (v, l) ->
                        Column(Modifier.weight(1f)) {
                            ScoreText(v, style = MaterialTheme.typography.headlineSmall, color = cs.primary)
                            Text(l, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

fun statsIcons(s: ViewerStats): List<Triple<androidx.compose.ui.graphics.vector.ImageVector, String, String>> = statsTriple(s).let { t ->
    listOf(
        Triple(AppIcons.Titles.on, t[0].first, "Titles"),
        Triple(if (s.type == MediaType.Anime) AppIcons.TimeWatched.on else AppIcons.Chapters.on, t[1].first, t[1].second),
        Triple(AppIcons.MeanScore.on, t[2].first, "Mean score"),
    )
}

private fun statsTriple(s: ViewerStats): List<Pair<String, String>> = listOf(
    "${s.titles}" to "Titles",
    (if (s.type == MediaType.Anime) String.format("%.1f", s.daysOrVolumes) else "${s.episodesOrChapters}") to
        (if (s.type == MediaType.Anime) "Days watched" else "Chapters read"),
    meanIn(s.mean, Proto.scoreFormat) to "Mean score",
)

@Composable
private fun StatsHalf(s: ViewerStats, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(s.type.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(76.dp))
        if (Proto.iconFirst) statsIcons(s).forEach { (icon, v, h) -> Box(Modifier.weight(1f)) { IconValue(icon, v, h, MaterialTheme.typography.titleMedium, cs.primary, 18.dp) } }
        else statsTriple(s).forEach { (v, l) ->
            Column(Modifier.weight(1f)) {
                ScoreText(v, style = MaterialTheme.typography.titleLarge, color = cs.primary)
                Text(l, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            }
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
    }
}

@Composable
private fun PlaceholderStatsCard(modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, modifier = modifier.height(108.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(64.dp, 16.dp).clip(CircleShape).background(cs.surfaceContainerHighest))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(3) { Box(Modifier.size(40.dp, 28.dp).clip(MaterialTheme.shapes.extraSmall).background(cs.surfaceContainerHighest)) }
            }
        }
    }
}

// --- Stats -------------------------------------------------------------------------------------------------------------

@Composable
private fun StatsScreen(ui: Ui, initial: MediaType, back: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val type = initial
    val s = remember(ui.catalogue, type) { viewerStats(ui.catalogue, type) }
    val tabs = if (type == MediaType.Anime) listOf("Overview", "Genres", "Tags", "Staff", "Voice actors", "Studios") else listOf("Overview", "Genres", "Tags", "Staff")
    var tab by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            HintIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = back)
            Text("${type.name} stats", style = MaterialTheme.typography.titleLarge)
        }
        PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = 16.dp, containerColor = cs.background) {
            tabs.forEachIndexed { i, label -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label) }) }
        }
        if (tab == 0) StatsOverview(ui, s) else StatsList(ui, s, tabs[tab])
    }
}

@Composable
private fun StatsOverview(ui: Ui, s: ViewerStats) {
    val cs = MaterialTheme.colorScheme
    val format = Proto.scoreFormat
    val anime = s.type == MediaType.Anime
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
        Spacer(Modifier.height(12.dp))
        // Totals as tonal tiles, like Media details' stat strip.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "${s.titles}" to "Titles",
                "${s.episodesOrChapters}" to (if (anime) "Episodes watched" else "Chapters read"),
                String.format("%.1f", s.daysOrVolumes) to (if (anime) "Days watched" else "Volumes read"),
                meanIn(s.mean, format) to "Mean score",
                String.format("%.1f", if (format == ScoreFormat.Point100) s.deviation else s.deviation / 10) to "Standard deviation",
            ).forEachIndexed { i, (v, l) ->
                if (Proto.iconFirst) {
                    val icons = listOf(AppIcons.Titles.on, AppIcons.progress(s.type).on, if (anime) AppIcons.TimeWatched.on else AppIcons.Volumes.on, AppIcons.MeanScore.on, null)
                    IconStatTile(icons[i], if (icons[i] == null) "± $v" else v, l)
                } else Surface(shape = MaterialTheme.shapes.medium, color = cs.surfaceContainerHigh) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        ScoreText(v, style = MaterialTheme.typography.titleMedium)
                        Text(l, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        // Sections in adaptive columns: one on phones, two from medium width.
        val sections: List<Pair<String, @Composable () -> Unit>> = listOf(
            "Score" to { BarChart(scoreBuckets(s, format), unit = if (anime) "titles" else "titles") },
            "Length" to { BarChart(lengthBuckets(s), unit = "titles") },
            "Status" to { StackedBar(statusParts(s)) },
            "Format" to { StackedBar(s.entries.groupBy { formatLabel(it.media.format) }.map { it.key to it.value.size }.sortedByDescending { it.second }) },
            "Release year" to { BarChart(s.entries.groupBy { it.media.seasonYear ?: 2000 }.toSortedMap().map { (y, l) -> Bucket("$y", l.size, l) }, unit = "titles") },
        )
        val columns = if (ui.wide) 2 else 1
        sections.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (title, chart) ->
                    Surface(shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, modifier = Modifier.weight(1f).padding(bottom = 12.dp)) {
                        Column(Modifier.padding(16.dp)) {
                            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(12.dp))
                            chart()
                        }
                    }
                }
                if (row.size < columns) Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(96.dp))
    }
}

class Bucket(val label: String, val count: Int, val entries: List<Entry>)

private fun scoreBuckets(s: ViewerStats, format: ScoreFormat): List<Bucket> {
    val scored = s.entries.filter { it.score != null }
    fun raw(e: Entry) = (e.score!! * 10).roundToInt()
    val groups: Map<String, List<Entry>> = when (format) {
        ScoreFormat.Point100 -> scored.groupBy { "${(raw(it) / 5.0).roundToInt() * 5}" }
        ScoreFormat.Point10Decimal -> scored.groupBy { val r = (raw(it) / 5.0).roundToInt() * 5; if (r % 10 == 0) "${r / 10}" else "${r / 10}.5" }
        ScoreFormat.Point10 -> scored.groupBy { "${raw(it) / 10}" }
        ScoreFormat.Point5 -> scored.groupBy { "${stars(raw(it))}★" }
        ScoreFormat.Point3 -> scored.groupBy { smiley(raw(it)) }
    }
    // Only buckets with entries, in score order.
    return groups.entries.sortedBy { scored.indexOfFirst { e -> e in it.value }.let { _ -> it.value.minOf(::raw) } }.map { Bucket(it.key, it.value.size, it.value) }
}

private fun lengthBuckets(s: ViewerStats): List<Bucket> {
    val bins = if (s.type == MediaType.Anime) listOf(1 to "1", 6 to "2–6", 16 to "7–16", 28 to "17–28", 55 to "29–55", 100 to "56–100", Int.MAX_VALUE to "101+")
    else listOf(10 to "1–10", 50 to "11–50", 100 to "51–100", 300 to "101–300", Int.MAX_VALUE to "301+")
    val grouped = s.entries.groupBy { e -> val n = e.media.total ?: e.progress; bins.first { n <= it.first }.second }
    return bins.mapNotNull { (_, label) -> grouped[label]?.let { Bucket(label, it.size, it) } }
}

private fun statusParts(s: ViewerStats): List<Pair<String, Int>> =
    EntryStatus.entries.mapNotNull { st -> s.entries.count { it.status == st }.takeIf { it > 0 }?.let { st.label(s.type) to it } }

/** Vertical bars, a `core:designsystem` component: a tooltip on tap or hover with titles, time and mean score. */
@Composable
fun BarChart(buckets: List<Bucket>, unit: String) {
    val cs = MaterialTheme.colorScheme
    if (buckets.isEmpty()) return Text("Nothing to show yet", color = cs.onSurfaceVariant)
    var hovered by remember(buckets) { mutableIntStateOf(-1) }
    val max = buckets.maxOf { it.count }.coerceAtLeast(1)
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val widthPx = with(density) { maxWidth.toPx() }
        Column {
            Canvas(
                Modifier.fillMaxWidth().height(132.dp).pointerInput(buckets) {
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent()
                            val x = e.changes.first().position.x
                            hovered = if (e.type == PointerEventType.Exit) -1 else (x / (size.width / buckets.size)).toInt().coerceIn(buckets.indices)
                        }
                    }
                },
            ) {
                val slot = size.width / buckets.size
                val w = (slot * 0.62f).coerceAtMost(36.dp.toPx())
                buckets.forEachIndexed { i, b ->
                    val h = (size.height - 4.dp.toPx()) * b.count / max
                    val x = i * slot + (slot - w) / 2
                    drawRoundRect(
                        if (i == hovered) cs.primary else cs.primary.copy(alpha = 0.55f),
                        Offset(x, size.height - h), Size(w, h), CornerRadius(6.dp.toPx()),
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                buckets.forEach { b ->
                    ScoreText(b.label, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(1f), maxLines = 1)
                }
            }
        }
        if (hovered in buckets.indices) {
            val b = buckets[hovered]
            val slotPx = widthPx / buckets.size
            val x = with(density) { (slotPx * hovered + slotPx / 2).toDp() } - 70.dp
            val mean = b.entries.mapNotNull { it.score?.times(10) }.takeIf { it.isNotEmpty() }?.average()
            Surface(
                shape = MaterialTheme.shapes.small, color = cs.inverseSurface, shadowElevation = 4.dp,
                modifier = Modifier.offset { IntOffset(with(density) { x.coerceIn(0.dp, maxWidth - 140.dp).roundToPx() }, 0) }.width(140.dp),
            ) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    ScoreText(b.label, style = MaterialTheme.typography.labelLarge, color = cs.inverseOnSurface)
                    Text("${b.count} $unit", style = MaterialTheme.typography.labelSmall, color = cs.inverseOnSurface)
                    val units = b.entries.sumOf { it.progress }
                    Text(if (b.entries.firstOrNull()?.media?.type == MediaType.Manga) "$units chapters" else countdown(b.entries.sumOf { it.progress * (it.media.duration ?: 24) } * 60L), style = MaterialTheme.typography.labelSmall, color = cs.inverseOnSurface)
                    mean?.let { ScoreText("Mean ${meanIn(it, Proto.scoreFormat)}", style = MaterialTheme.typography.labelSmall, color = cs.inverseOnSurface) }
                }
            }
        }
    }
}

/** One stacked horizontal bar with legend chips (count and percent). */
@Composable
fun StackedBar(parts: List<Pair<String, Int>>) {
    val cs = MaterialTheme.colorScheme
    val colors = listOf(cs.primary, cs.tertiary, cs.secondary, cs.primaryContainer, cs.tertiaryContainer, cs.outline)
    val total = parts.sumOf { it.second }.coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().height(20.dp).clip(CircleShape), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            parts.forEachIndexed { i, (_, n) -> Box(Modifier.weight(n.toFloat()).fillMaxSize().background(colors[i % colors.size])) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            parts.forEachIndexed { i, (label, n) ->
                Surface(shape = MaterialTheme.shapes.small, color = cs.surfaceContainerHighest) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(colors[i % colors.size]))
                        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 6.dp))
                        Text("$n · ${n * 100 / total}%", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
        }
    }
}

private class StatRow(val name: String, val image: String?, val titles: Int, val mean: Double, val minutes: Int, val chapters: Int)

@Composable
private fun StatsList(ui: Ui, s: ViewerStats, kind: String) {
    val cs = MaterialTheme.colorScheme
    var sort by remember(kind) { mutableIntStateOf(0) }
    val anime = s.type == MediaType.Anime
    val rows = remember(kind, s) { statRows(ui.catalogue, s, kind) }
    val sorted = when (sort) {
        1 -> rows.sortedByDescending { it.mean }
        2 -> rows.sortedByDescending { if (anime) it.minutes else it.chapters }
        else -> rows.sortedByDescending { it.titles }
    }
    val withImage = kind == "Staff" || kind == "Voice actors"
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Titles", "Mean score", if (anime) "Time" else "Chapters").forEachIndexed { i, label ->
                FilterChip(selected = sort == i, onClick = { sort = i }, label = { Text(label) })
            }
        }
        Text("Your top 30 by ${listOf("titles", "mean score", if (anime) "time" else "chapters")[sort]}", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(340.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(sorted) { i, r ->
                Surface(onClick = {}, shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("#${i + 1}", style = MaterialTheme.typography.titleMedium, color = cs.primary, modifier = Modifier.width(44.dp))
                        if (withImage) {
                            Cover(r.image, null, MaterialTheme.shapes.small, Modifier.size(44.dp, 60.dp))
                            Spacer(Modifier.width(12.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(r.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            ScoreText(
                                listOf("${r.titles} titles", "Mean ${meanIn(r.mean, Proto.scoreFormat)}", if (anime) countdown(r.minutes * 60L) else "${r.chapters} ch").joinToString(" · "),
                                style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun statRows(c: Catalogue, s: ViewerStats, kind: String): List<StatRow> {
    val rng = java.util.Random(kind.hashCode().toLong())
    fun invent(name: String, image: String?) = StatRow(name, image, 1 + rng.nextInt(12), 60.0 + rng.nextInt(35), 200 + rng.nextInt(6000), 20 + rng.nextInt(900))
    return when (kind) {
        "Genres" -> s.entries.flatMap { e -> e.media.genres.map { it to e } }.groupBy({ it.first }, { it.second }).map { (g, l) ->
            StatRow(g, null, l.size, l.mapNotNull { it.score?.times(10) }.average().takeUnless { it.isNaN() } ?: 0.0, l.sumOf { it.progress * (it.media.duration ?: 24) }, l.sumOf { it.progress })
        }
        "Tags" -> s.entries.flatMap { e -> e.media.tags.filter { !it.spoiler }.take(5).map { it.name to e } }.groupBy({ it.first }, { it.second }).map { (g, l) ->
            StatRow(g, null, l.size, l.mapNotNull { it.score?.times(10) }.average().takeUnless { it.isNaN() } ?: 0.0, l.sumOf { it.progress * (it.media.duration ?: 24) }, l.sumOf { it.progress })
        }
        "Staff" -> c.heroes.flatMap { it.staff }.distinctBy { it.staff.id }.take(30).map { invent(it.staff.name, it.staff.image) }
        "Voice actors" -> c.heroes.flatMap { it.characters }.mapNotNull { it.voiceActor }.distinctBy { it.id }.take(30).map { invent(it.name, it.image) }
        else -> s.entries.mapNotNull { it.media.studio }.groupingBy { it }.eachCount().map { (n, k) -> invent(n, null).let { StatRow(n, null, k, it.mean, it.minutes, it.chapters) } }
    }.take(30)
}

// --- Favourites ------------------------------------------------------------------------------------------------------

fun favouriteMedia(c: Catalogue, type: MediaType): List<Media> =
    c.library.filter { it.media.type == type && (it.score ?: 0.0) >= 8.5 }.map { it.media } +
        (if (type == MediaType.Anime) c.animeTop else c.mangaTop).take(6)

@Composable
private fun FavouritesScreen(ui: Ui, editing: Boolean) {
    val cs = MaterialTheme.colorScheme
    val tabs = listOf("Anime", "Manga", "Characters", "Staff", "Studios")
    var tab by remember { mutableIntStateOf(0) }
    val option = Proto.optionOf(Screen.Profile)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (editing) {
                TextButton(onClick = { Proto.part[Screen.Profile] = 2 }) { Text("Cancel") }
                Text("Edit order", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).padding(start = 8.dp))
                Button(onClick = { Proto.part[Screen.Profile] = 2 }, modifier = Modifier.padding(end = 8.dp)) { Text("Done") }
            } else {
                HintIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = { Proto.part[Screen.Profile] = 0 })
                Text("Favourites", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = { Proto.part[Screen.Profile] = 3 }) {
                    Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp))
                    Text("Edit order", modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
        PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = 16.dp, containerColor = cs.background) {
            tabs.forEachIndexed { i, label -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label) }, enabled = !editing || i == tab) }
        }
        if (editing) {
            Text("Drag a tile, or use its menu: Move earlier, Move later", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, top = 10.dp))
        }
        data class Tile(val title: String, val image: String?, val color: Color?, val media: Media?)
        val tiles: List<Tile> = when (tab) {
            0 -> favouriteMedia(ui.catalogue, MediaType.Anime).map { Tile(it.title, it.coverLarge, it.color, it) }
            1 -> favouriteMedia(ui.catalogue, MediaType.Manga).map { Tile(it.title, it.coverLarge, it.color, it) }
            2 -> ui.catalogue.heroes.flatMap { it.characters }.take(12).map { Tile(it.character.name, it.character.image, null, null) }
            3 -> ui.catalogue.heroes.flatMap { it.staff }.distinctBy { it.staff.id }.take(9).map { Tile(it.staff.name, it.staff.image, null, null) }
            else -> ui.catalogue.anime.mapNotNull { it.studio }.distinct().take(6).map { Tile(it, null, null, null) }
        }
        val studios = tab == 4
        LazyVerticalGrid(
            columns = GridCells.Adaptive(if (studios) 240.dp else 112.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            itemsIndexed(tiles) { i, tile ->
                if (studios) {
                    Surface(shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(tile.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            if (editing) Icon(Icons.Rounded.DragIndicator, "Drag to reorder", tint = cs.onSurfaceVariant)
                        }
                    }
                } else {
                    val lifted = editing && i == 1
                    Column(Modifier.then(if (lifted) Modifier.offset(x = 10.dp, y = (-6).dp) else Modifier).clickable(enabled = !editing) { tile.media?.let(ui.open) }) {
                        Box {
                            Cover(
                                tile.image, tile.color, MaterialTheme.shapes.medium,
                                Modifier.fillMaxWidth().aspectRatio(2f / 3f).then(if (lifted) Modifier.shadow(12.dp, MaterialTheme.shapes.medium) else Modifier),
                            )
                            if (option == 1 && !editing) {
                                Box(
                                    Modifier.matchParentSize().clip(MaterialTheme.shapes.medium)
                                        .background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color(0xDD000000))),
                                )
                                Text(tile.title, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.BottomStart).padding(8.dp))
                            }
                            if (editing) {
                                Surface(shape = CircleShape, color = cs.surfaceContainerHighest.copy(alpha = 0.92f), modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                                    Icon(Icons.Rounded.DragIndicator, "Drag to reorder", Modifier.padding(4.dp))
                                }
                            }
                        }
                        if (option != 1 || editing) {
                            Text(tile.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
        }
    }
}

/** The heart on Media details and the credit pages: filled when a favourite, hidden for a Guest. */
@Composable
fun Heart(on: Boolean) {
    Icon(Icons.Rounded.Favorite, if (on) "Remove from favourites" else "Add to favourites", tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
}
