// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 13, Design language). Throwaway.
// Variant C, "Poster": cover art first. The Standard item is a poster in a grid, with the progress, the marks and +1
// on the cover; Compact is a dense row. Airs today is a row of banner cards. Media details is immersive: the cover,
// blurred, behind a centred hero, and the whole screen takes the cover's colour.

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.vlamikx.anikanso.app.desktop.prototype

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object PosterScreens : VariantScreens {

    @Composable
    override fun Home(ui: Ui) {
        val t = LocalTokens.current
        Column(Modifier.fillMaxSize()) {
            PosterTopBar("Home", ui) {
                if (!ui.guest) IconButton(onClick = {}) { BadgedBox(badge = { Badge { Text("3") } }) { Icon(Icons.Outlined.Notifications, "Notifications") } }
            }
            if (ui.guest) {
                LoginCard("Your shows, ready to continue", "Log in to see what's next in your Library and what airs today.", "Browse Discover", { ui.goTo(Screen.Discover) })
                return@Column
            }
            val cont = remember(ui.catalogue) { ui.catalogue.continueEntries }
            val today = ui.catalogue.airsToday
            LazyVerticalGrid(
                columns = GridCells.Adaptive(if (ui.layout == ListLayout.Standard) t.standardMinColumn else t.compactMinColumn),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (today.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) { PosterHeader("Airs today", null) }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) { items(today) { PosterAirsTodayCard(it, ui) } }
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) { PosterHeader("Continue", null) }
                itemsIndexed(cont, key = { _, e -> e.media.id }) { _, e -> PosterEntryItem(e, ui, showStatus = false) }
            }
        }
    }

    @Composable
    override fun Library(ui: Ui) {
        val t = LocalTokens.current
        var type by remember { mutableStateOf(MediaType.Anime) }
        var tabIndex by remember(type) { mutableIntStateOf(0) }
        val cs = MaterialTheme.colorScheme
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().height(68.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                PillSwitch(type) { type = it }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = {}) { Icon(Icons.Rounded.Search, "Search") }
                IconButton(onClick = {}) { Icon(Icons.AutoMirrored.Rounded.Sort, "Sort") }
                PosterLayoutToggle(ui)
            }
            if (ui.guest) {
                LoginCard("Your Library", "Track what you watch and read, and keep your AniList lists with you, even offline.", null, {})
                return@Column
            }
            if (ui.pending > 0) {
                Text("${ui.pending} ${if (ui.pending == 1) "change" else "changes"} waiting to sync", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
            }
            val tabs = libraryTabs(ui, type)
            val selected = tabIndex.coerceIn(tabs.indices)
            // The status tabs as pills: the selected one filled.
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(tabs) { i, tab ->
                    val on = i == selected
                    Surface(
                        onClick = { tabIndex = i },
                        shape = CircleShape,
                        color = if (on) cs.primary else cs.surfaceContainerHigh,
                        contentColor = if (on) cs.onPrimary else cs.onSurface,
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(tab.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text("${tab.count}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 6.dp).alpha70())
                        }
                    }
                }
            }
            val tab = tabs[selected]
            LazyVerticalGrid(
                columns = GridCells.Adaptive(if (ui.layout == ListLayout.Standard) t.standardMinColumn else t.compactMinColumn),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(tab.entries, key = { _, e -> e.media.id }) { _, e -> PosterEntryItem(e, ui, showStatus = tab.customList) }
            }
        }
    }

    @Composable
    override fun Discover(ui: Ui) {
        var type by remember { mutableStateOf(MediaType.Anime) }
        var chart by remember { mutableStateOf<DiscoverRow?>(null) }
        chart?.let { row -> return PosterChart(row, ui) { chart = null } }
        val t = LocalTokens.current
        val cs = MaterialTheme.colorScheme
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Discover", style = MaterialTheme.typography.headlineLarge)
                    Surface(shape = CircleShape, color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                        Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Search, null)
                            Text("Search anime, manga, characters, staff", Modifier.padding(start = 12.dp), color = cs.onSurfaceVariant)
                        }
                    }
                    PillSwitch(type) { type = it }
                }
            }
            items(discoverRows(ui.catalogue, type)) { row ->
                Column(Modifier.padding(bottom = 18.dp)) {
                    Box(Modifier.padding(horizontal = 16.dp)) { PosterHeader(row.title) { chart = row } }
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(row.media.take(15)) { m -> PosterMediaTile(m, ui, rank = null, Modifier.width(t.posterWidth)) }
                        item { PosterSeeAll(row, Modifier.width(t.posterWidth)) { chart = row } }
                    }
                }
            }
        }
    }

    @Composable
    override fun Details(ui: Ui, media: Media) {
        val details = ui.catalogue.details(media.id)
        val entry = ui.entryFor(media)
        val t = LocalTokens.current
        CoverTheme(media.color) {
            val cs = MaterialTheme.colorScheme
            Surface(color = cs.background, modifier = Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Column(Modifier.widthIn(max = t.maxContentWidth).verticalScroll(rememberScrollState())) {
                        Box(Modifier.fillMaxWidth().height(470.dp)) {
                            Cover(media.banner ?: media.coverXL, media.color, RectangleShape, Modifier.fillMaxSize().blur(26.dp))
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to cs.background.copy(alpha = 0.25f), 0.55f to cs.background.copy(alpha = 0.55f), 1f to cs.background)))
                            Row(Modifier.fillMaxWidth().padding(8.dp)) {
                                CircleIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", ui.back)
                                Spacer(Modifier.weight(1f))
                                CircleIcon(Icons.Rounded.MoreVert, "More") {}
                            }
                            Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp, start = 24.dp, end = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Cover(media.coverXL, media.color, MaterialTheme.shapes.large, Modifier.shadow(18.dp, MaterialTheme.shapes.large).size(160.dp, 230.dp))
                                Spacer(Modifier.height(18.dp))
                                Text(media.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                Text(media.metaLine(), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                            media.genres.forEach { g ->
                                Surface(shape = CircleShape, color = cs.secondaryContainer) {
                                    Text(g, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        PosterEntryActions(media, entry, ui)
                        Spacer(Modifier.height(16.dp))
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(statItems(media)) { (value, label) ->
                                Surface(shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHigh, modifier = Modifier.widthIn(min = 112.dp)) {
                                    Column(Modifier.padding(14.dp)) {
                                        Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(label, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        DetailsSections(media.copy(genres = emptyList()), details, PosterSectionStyle(), ui)
                    }
                }
            }
        }
    }
}

private fun Modifier.alpha70() = this.alpha(0.7f)

@Composable
private fun PosterSectionStyle(): SectionStyle {
    val cs = MaterialTheme.colorScheme
    val shapes = MaterialTheme.shapes
    return SectionStyle(
        header = { title, seeAll -> PosterHeader(title, if (seeAll) ({}) else null) },
        container = { content -> content() },
        chip = { text, emphasized ->
            Surface(shape = CircleShape, color = if (emphasized) cs.primary else cs.secondaryContainer, contentColor = if (emphasized) cs.onPrimary else cs.onSecondaryContainer) {
                Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
            }
        },
        characterShape = shapes.large,
        posterShape = shapes.medium,
        barCorner = 10.dp,
        barWidth = 0.78f,
    )
}

@Composable
private fun PosterTopBar(title: String, ui: Ui, actions: @Composable () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().height(68.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
            actions()
        }
        if (ui.pending > 0) {
            Text("${ui.pending} ${if (ui.pending == 1) "change" else "changes"} waiting to sync", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
        }
    }
}

@Composable
private fun PosterHeader(text: String, onSeeAll: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (onSeeAll != null) {
            Surface(onClick = onSeeAll, shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                Text("See all", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
            }
        }
    }
}

/** The Anime | Manga switch as one pill with a filled half. */
@Composable
private fun PillSwitch(type: MediaType, onType: (MediaType) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.clip(CircleShape).background(cs.surfaceContainerHigh).padding(4.dp)) {
        MediaType.entries.forEach { mt ->
            val on = mt == type
            Text(
                mt.name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (on) cs.onPrimary else cs.onSurfaceVariant,
                modifier = Modifier.clip(CircleShape).background(if (on) cs.primary else Color.Transparent).clickable { onType(mt) }.padding(horizontal = 18.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun PosterLayoutToggle(ui: Ui) {
    IconButton(onClick = { ui.setLayout(if (ui.layout == ListLayout.Standard) ListLayout.Compact else ListLayout.Standard) }) {
        Icon(if (ui.layout == ListLayout.Standard) Icons.Rounded.ViewAgenda else Icons.Rounded.ViewModule, "Switch layout")
    }
}

@Composable
private fun CircleIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    Box(Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, description)
    }
}

private val OnCover = TextStyle(color = Color.White, shadow = Shadow(Color(0x99000000), blurRadius = 6f))

@Composable
private fun CoverPill(text: String, container: Color, content: Color, modifier: Modifier = Modifier, icon: Boolean = false) {
    Row(modifier.clip(CircleShape).background(container).padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon) Icon(Icons.Rounded.Check, null, Modifier.size(12.dp), tint = content)
        Text(text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = content)
    }
}

@Composable
private fun PosterEntryItem(entry: Entry, ui: Ui, showStatus: Boolean) {
    val e = ui.live(entry)
    val cs = MaterialTheme.colorScheme
    val canPlusOne = e.status == EntryStatus.Current || e.status == EntryStatus.Repeating || entry.status == EntryStatus.Current
    val mark: Pair<String, Boolean>? = when {
        showStatus || e.status != entry.status -> e.status.label(e.media.type) to false
        e.status == EntryStatus.Repeating -> e.status.label(e.media.type) to false
        e.newCount > 0 -> "${e.newCount} new" to false
        e.caughtUp && e.status == EntryStatus.Current -> "Caught up" to true
        else -> null
    }
    if (ui.layout == ListLayout.Standard) {
        Box(Modifier.aspectRatio(2f / 3f).clip(MaterialTheme.shapes.medium).clickable { ui.open(e.media) }) {
            Cover(e.media.coverLarge, e.media.color, MaterialTheme.shapes.medium, Modifier.fillMaxSize())
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.5f).background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000)))))
            Column(Modifier.align(Alignment.BottomStart).padding(start = 8.dp, end = 8.dp, bottom = 10.dp)) {
                Text(e.media.title, style = MaterialTheme.typography.labelLarge.merge(OnCover), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(e.progressText(), e.score?.let { "★ ${scoreText(it)}" }).joinToString("  "),
                    style = MaterialTheme.typography.labelSmall.merge(OnCover).copy(color = Color.White.copy(alpha = 0.85f)),
                )
            }
            e.progressFraction?.let { f ->
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.25f))) {
                    Box(Modifier.fillMaxWidth(f).fillMaxHeight().background(cs.primary))
                }
            }
            mark?.let { (text, check) -> CoverPill(text, if (check) cs.tertiaryContainer else cs.primary, if (check) cs.onTertiaryContainer else cs.onPrimary, Modifier.padding(6.dp), icon = check) }
            if (canPlusOne && e.canIncrement) {
                val enabled = true
                Box(
                    Modifier.align(Alignment.TopEnd).padding(6.dp).size(36.dp).clip(CircleShape)
                        .background(if (enabled) cs.primaryContainer else Color(0x66000000))
                        .then(if (enabled) Modifier.clickable { ui.plusOne(entry) } else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("+1", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = if (enabled) cs.onPrimaryContainer else Color.White.copy(alpha = 0.6f))
                }
            }
        }
    } else {
        Surface(onClick = { ui.open(e.media) }, shape = MaterialTheme.shapes.medium, color = cs.surfaceContainer) {
            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Cover(e.media.coverMedium, e.media.color, RoundedCornerShape(8.dp), Modifier.size(44.dp, 64.dp))
                Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(e.media.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(e.progressText(), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        e.score?.let { Text("★ ${scoreText(it)}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
                        mark?.let { (text, check) -> CoverPill(text, if (check) cs.tertiaryContainer else cs.primary, if (check) cs.onTertiaryContainer else cs.onPrimary, icon = check) }
                    }
                    e.progressFraction?.let { f ->
                        Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(cs.surfaceContainerHighest)) {
                            Box(Modifier.fillMaxWidth(f).fillMaxHeight().background(cs.primary))
                        }
                    }
                }
                if (canPlusOne) {
                    Button(onClick = { ui.plusOne(entry) }, enabled = e.canIncrement, shape = CircleShape, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(44.dp)) {
                        Text("+1", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PosterAirsTodayCard(item: AirsToday, ui: Ui) {
    val m = item.entry.media
    val tint = m.color ?: MaterialTheme.colorScheme.primary
    Box(Modifier.size(272.dp, 116.dp).clip(MaterialTheme.shapes.large).clickable { ui.open(m) }) {
        Cover(m.banner ?: m.coverLarge, m.color, RectangleShape, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.85f), tint.copy(alpha = 0.35f)))))
        Row(Modifier.fillMaxSize().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(m.coverMedium, m.color, RoundedCornerShape(8.dp), Modifier.size(64.dp, 92.dp))
            Column(Modifier.padding(start = 12.dp)) {
                Text(if (item.aired) "Aired" else clockTime(item.airingAt), style = MaterialTheme.typography.headlineSmall.merge(OnCover))
                Text("Ep ${item.episode}", style = MaterialTheme.typography.labelLarge.merge(OnCover), fontWeight = FontWeight.Bold)
                Text(m.title, style = MaterialTheme.typography.labelMedium.merge(OnCover).copy(color = Color.White.copy(alpha = 0.85f)), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun PosterMediaTile(m: Media, ui: Ui, rank: Int?, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val entry = if (ui.guest) null else ui.entryFor(m)
    Box(modifier.aspectRatio(2f / 3f).clip(MaterialTheme.shapes.medium).clickable { ui.open(m) }) {
        Cover(m.coverLarge, m.color, MaterialTheme.shapes.medium, Modifier.fillMaxSize())
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.45f).background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000)))))
        Text(m.title, style = MaterialTheme.typography.labelLarge.merge(OnCover), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.BottomStart).padding(8.dp))
        m.averageScore?.let {
            Row(Modifier.padding(6.dp).clip(CircleShape).background(Color(0xB3000000)).padding(horizontal = 7.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Star, null, Modifier.size(12.dp), tint = Color(0xFFFFC94D))
                Text("$it%", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 2.dp))
            }
        }
        entry?.let { CoverPill(it.status.label(m.type), cs.primary, cs.onPrimary, Modifier.align(Alignment.TopEnd).padding(6.dp)) }
        rank?.let {
            Text("#$it", style = MaterialTheme.typography.displaySmall.merge(OnCover), fontWeight = FontWeight.Black, modifier = Modifier.align(Alignment.CenterStart).offset(x = 6.dp, y = 10.dp))
        }
    }
}

@Composable
private fun PosterSeeAll(row: DiscoverRow, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(modifier.aspectRatio(2f / 3f).clip(MaterialTheme.shapes.medium).background(cs.surfaceContainerHigh).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.size(84.dp, 110.dp)) {
            row.media.drop(15).take(3).ifEmpty { row.media.take(3) }.forEachIndexed { i, m ->
                Cover(m.coverMedium, m.color, RoundedCornerShape(6.dp), Modifier.align(Alignment.Center).offset(x = ((i - 1) * 14).dp).rotate((i - 1) * 8f).size(52.dp, 74.dp).border(2.dp, cs.surfaceContainerHigh, RoundedCornerShape(6.dp)))
            }
        }
        Text("See all", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp))
    }
}

@Composable
private fun PosterEntryActions(media: Media, entry: Entry?, ui: Ui) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        when {
            ui.guest -> FilledTonalButton(onClick = {}, shape = CircleShape, modifier = Modifier.weight(1f).height(56.dp)) { Text("Log in to track this", fontWeight = FontWeight.Bold) }
            entry == null -> Button(onClick = {}, shape = CircleShape, modifier = Modifier.weight(1f).height(56.dp)) { Text("Add to Planning", fontWeight = FontWeight.Bold) }
            else -> {
                FilledTonalButton(onClick = {}, shape = CircleShape, modifier = Modifier.weight(1f).height(56.dp)) {
                    Text(entry.status.label(media.type), fontWeight = FontWeight.Bold)
                    Icon(Icons.Rounded.KeyboardArrowDown, null)
                }
                val current = entry.status == EntryStatus.Current || entry.status == EntryStatus.Repeating
                Button(
                    onClick = { ui.plusOne(entry) },
                    enabled = current && entry.canIncrement,
                    shape = CircleShape,
                    modifier = Modifier.weight(1.2f).height(56.dp),
                    colors = ButtonDefaults.buttonColors(),
                ) {
                    Text(entry.progressText(), fontWeight = FontWeight.Bold)
                    if (current) Text("  +1", fontWeight = FontWeight.ExtraBold)
                }
                Surface(shape = CircleShape, color = cs.surfaceContainerHigh, modifier = Modifier.size(56.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(Icons.Rounded.Star, null, Modifier.size(16.dp), tint = cs.primary)
                        Text(entry.score?.let(::scoreText) ?: "—", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PosterChart(row: DiscoverRow, ui: Ui, back: () -> Unit) {
    val t = LocalTokens.current
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Text(row.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            PosterLayoutToggle(ui)
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(if (ui.layout == ListLayout.Standard) t.standardMinColumn else t.compactMinColumn),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(row.media) { i, m ->
                if (ui.layout == ListLayout.Standard) {
                    PosterMediaTile(m, ui, rank = if (row.ranked) i + 1 else null)
                } else {
                    val entry = if (ui.guest) null else ui.entryFor(m)
                    Surface(onClick = { ui.open(m) }, shape = MaterialTheme.shapes.medium, color = cs.surfaceContainer) {
                        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (row.ranked) Text("#${i + 1}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = cs.primary, modifier = Modifier.width(52.dp))
                            Cover(m.coverMedium, m.color, RoundedCornerShape(8.dp), Modifier.size(44.dp, 64.dp))
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(m.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(listOfNotNull(formatLabel(m.format), m.seasonYear?.toString(), m.lengthText()).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                entry?.let { CoverPill(it.status.label(m.type), cs.primary, cs.onPrimary) }
                            }
                            m.averageScore?.let { Text("$it%", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }
}
