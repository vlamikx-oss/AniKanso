// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 13, Design language). Throwaway.
// Variant A, "Shelf": Material 3's tonal cards, covers lead. A Standard row is a card with a cover, a progress bar
// and a separate +1 button; Compact keeps a small cover. Media details opens on the banner with the cover over it.

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.vlamikx.anikanso.app.desktop.prototype

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewHeadline
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

object ShelfScreens : VariantScreens {

    @Composable
    override fun Home(ui: Ui) {
        val t = LocalTokens.current
        Column(Modifier.fillMaxSize()) {
            ShelfTopBar("Home", ui, bell = !ui.guest)
            if (ui.guest) {
                LoginCard("Your shows, ready to continue", "Log in to see what's next in your Library and what airs today.", "Browse Discover", { ui.goTo(Screen.Discover) })
                return@Column
            }
            val cont = remember(ui.catalogue) { ui.catalogue.continueEntries }
            val today = ui.catalogue.airsToday
            val minColumn = if (ui.layout == ListLayout.Standard) t.standardMinColumn else t.compactMinColumn
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minColumn),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(if (ui.layout == ListLayout.Standard) 12.dp else 0.dp),
            ) {
                if (today.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) { ShelfHeader("Airs today") }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(today) { ShelfAirsTodayCard(it, ui) }
                        }
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) { ShelfHeader("Continue") }
                itemsIndexed(cont, key = { _, e -> e.media.id }) { _, e -> ShelfEntryItem(e, ui, showStatus = false) }
            }
        }
    }

    @Composable
    override fun Library(ui: Ui) {
        val t = LocalTokens.current
        var type by remember { mutableStateOf(MediaType.Anime) }
        var tabIndex by remember(type) { mutableIntStateOf(0) }
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                SingleChoiceSegmentedButtonRow(Modifier.width(220.dp)) {
                    MediaType.entries.forEachIndexed { i, mt ->
                        SegmentedButton(
                            selected = type == mt,
                            onClick = { type = mt },
                            shape = SegmentedButtonDefaults.itemShape(i, 2),
                        ) { Text(mt.name) }
                    }
                }
                Spacer(Modifier.weight(1f))
                HintIconButton(Icons.Rounded.Search, "Search your Library") { Proto.part[Screen.Search] = 0; ui.goTo(Screen.Search) }
                HintIconButton(Icons.AutoMirrored.Rounded.Sort, "Sort") {}
                LayoutToggle(ui)
            }
            if (ui.guest) {
                LoginCard("Your Library", "Track what you watch and read, and keep your AniList lists with you, even offline.", null, {})
                return@Column
            }
            PendingLine(ui)
            val tabs = libraryTabs(ui, type)
            val selected = tabIndex.coerceIn(tabs.indices)
            PrimaryScrollableTabRow(selectedTabIndex = selected, edgePadding = 16.dp, containerColor = MaterialTheme.colorScheme.background) {
                tabs.forEachIndexed { i, tab ->
                    Tab(selected = i == selected, onClick = { tabIndex = i }, text = {
                        if (Proto.iconFirst) return@Tab IconFirstTab(tab, tab.status, type, i == selected)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tab.label)
                            Spacer(Modifier.width(6.dp))
                            Badge(containerColor = if (i == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest, contentColor = if (i == selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant) { Text("${tab.count}") }
                        }
                    })
                }
            }
            val tab = tabs[selected]
            LazyVerticalGrid(
                columns = GridCells.Adaptive(if (ui.layout == ListLayout.Standard) t.standardMinColumn else t.compactMinColumn),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(if (ui.layout == ListLayout.Standard) 12.dp else 0.dp),
            ) {
                itemsIndexed(tab.entries, key = { _, e -> e.media.id }) { _, e -> ShelfEntryItem(e, ui, showStatus = tab.customList) }
            }
        }
    }

    @Composable
    override fun Discover(ui: Ui) {
        var type by remember { mutableStateOf(MediaType.Anime) }
        var chart by remember { mutableStateOf<DiscoverRow?>(null) }
        chart?.let { row -> return ShelfChart(row, ui) { chart = null } }
        val t = LocalTokens.current
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Search, null)
                            Text("Search anime, manga, characters, staff", Modifier.padding(start = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    SingleChoiceSegmentedButtonRow(Modifier.width(220.dp)) {
                        MediaType.entries.forEachIndexed { i, mt ->
                            SegmentedButton(selected = type == mt, onClick = { type = mt }, shape = SegmentedButtonDefaults.itemShape(i, 2)) { Text(mt.name) }
                        }
                    }
                }
            }
            items(discoverRows(ui.catalogue, type)) { row ->
                Column(Modifier.padding(bottom = 20.dp)) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(row.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { chart = row }) { Text("See all") }
                    }
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(row.media.take(15)) { m -> ShelfPoster(m, ui) }
                        item {
                            Surface(onClick = { chart = row }, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.width(t.posterWidth).aspectRatio(2f / 3f)) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    Box(Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = MaterialTheme.colorScheme.onPrimary)
                                    }
                                    Text("See all", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                                }
                            }
                        }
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
                        // The hero: the banner, or the cover colour; the cover over its lower edge.
                        Box(Modifier.fillMaxWidth().height(316.dp)) {
                            Box(Modifier.fillMaxWidth().height(210.dp)) {
                                if (media.banner != null) {
                                    Cover(media.banner, media.color, RectangleShape, Modifier.fillMaxSize())
                                } else {
                                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(cs.primaryContainer, cs.tertiaryContainer))))
                                }
                                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to cs.background)))
                            }
                            Row(Modifier.fillMaxWidth().padding(8.dp)) {
                                ScrimIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", ui.back)
                                Spacer(Modifier.weight(1f))
                                ScrimIcon(Icons.Rounded.MoreVert, "More") {}
                            }
                            Row(Modifier.align(Alignment.BottomStart).padding(horizontal = 16.dp), verticalAlignment = Alignment.Bottom) {
                                Cover(media.coverXL, media.color, MaterialTheme.shapes.medium, Modifier.shadow(10.dp, MaterialTheme.shapes.medium).size(118.dp, 172.dp))
                                Column(Modifier.padding(start = 16.dp, bottom = 4.dp)) {
                                    Text(media.title, style = MaterialTheme.typography.headlineSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                    Text(media.metaLine(), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        ShelfEntryCard(media, entry, ui)
                        Spacer(Modifier.height(12.dp))
                        if (Proto.iconFirst) {
                            LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(iconStats(media)) { (icon, value, hint) -> IconStatTile(icon, value, hint) }
                            }
                        } else LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(statItems(media)) { (value, label) ->
                                Surface(shape = MaterialTheme.shapes.medium, color = cs.surfaceContainerHigh) {
                                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                        Text(value, style = MaterialTheme.typography.titleMedium)
                                        Text(label, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        DetailsSections(media, details, ShelfSectionStyle(), ui)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ShelfSectionStyle(): SectionStyle {
    val cs = MaterialTheme.colorScheme
    val shapes = MaterialTheme.shapes
    return SectionStyle(
        header = { title, seeAll ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (seeAll) TextButton(onClick = {}) { Text("See all") }
            }
        },
        container = { content ->
            Surface(shape = shapes.large, color = cs.surfaceContainerLow, modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth()) {
                Box(Modifier.padding(vertical = 16.dp)) { content() }
            }
        },
        chip = { text, emphasized ->
            Surface(shape = shapes.small, color = if (emphasized) cs.secondaryContainer else cs.surfaceContainerHighest) {
                Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
            }
        },
        characterShape = shapes.medium,
        posterShape = shapes.medium,
        barCorner = 6.dp,
        barWidth = 0.6f,
    )
}

@Composable
private fun ShelfEntryCard(media: Media, entry: Entry?, ui: Ui) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.large, color = cs.surfaceContainer, modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when {
                ui.guest -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Log in to track this", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Button(onClick = {}) { Text("Log in with AniList") }
                }
                entry == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = {}, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Add, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Add to Planning")
                    }
                    Spacer(Modifier.width(8.dp))
                    Hint("Other statuses") { OutlinedIconButton(onClick = {}) { Icon(Icons.Rounded.KeyboardArrowDown, "Other statuses") } }
                }
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalButton(onClick = {}) {
                            if (Proto.iconFirst) Icon(AppIcons.status(entry.status).on, null, Modifier.size(18.dp).padding(end = 0.dp))
                            if (Proto.iconFirst) Spacer(Modifier.width(8.dp))
                            Text(entry.status.label(media.type))
                            Icon(Icons.Rounded.KeyboardArrowDown, null)
                        }
                        Spacer(Modifier.weight(1f))
                        if (Proto.iconFirst) {
                            entry.score?.let { ScoreValue((it * 10).roundToInt(), MaterialTheme.typography.titleMedium, cs.primary, 18.dp) }
                                ?: IconValue(AppIcons.Score.off, "–", "Not scored yet", MaterialTheme.typography.titleMedium, cs.primary, 18.dp)
                        } else {
                            Icon(Icons.Rounded.Star, null, Modifier.size(18.dp), tint = cs.primary)
                            Text(entry.score?.let(::scoreText) ?: "No score", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            if (Proto.iconFirst) IconValue(AppIcons.progress(media.type).off, entry.progressShort(), entry.progressHint(), MaterialTheme.typography.titleSmall, cs.onSurface, 18.dp)
                            else Text(entry.progressText(), style = MaterialTheme.typography.titleSmall)
                            entry.progressFraction?.let { f ->
                                LinearProgressIndicator(progress = { f }, modifier = Modifier.padding(top = 6.dp).fillMaxWidth().height(6.dp), strokeCap = StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {})
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                        if (entry.status == EntryStatus.Current || entry.status == EntryStatus.Repeating) {
                            Button(onClick = { ui.plusOne(entry) }, enabled = entry.canIncrement) { Text("+1") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ScrimIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    Hint(description) { ScrimIconBox(icon, description, onClick) }
}

@Composable
private fun ScrimIconBox(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0x66000000)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, description, tint = Color.White)
    }
}

@Composable
internal fun ShelfTopBar(title: String, ui: Ui, bell: Boolean) {
    Column {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (bell) {
                Hint("Inbox · 3 new") {
                    IconButton(onClick = { ui.goTo(Screen.Inbox) }) {
                        BadgedBox(badge = { Badge { Text("3") } }) { Icon(Icons.Outlined.Notifications, "Inbox, 3 new") }
                    }
                }
            }
        }
        PendingLine(ui)
    }
}

@Composable
internal fun PendingLine(ui: Ui) {
    if (ui.pending == 0) return
    Row(Modifier.padding(horizontal = 16.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.CloudUpload, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "${ui.pending} ${if (ui.pending == 1) "change" else "changes"} waiting to sync",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

@Composable
internal fun LayoutToggle(ui: Ui) {
    HintIconButton(
        if (ui.layout == ListLayout.Standard) Icons.Rounded.ViewHeadline else Icons.Rounded.ViewAgenda,
        "Switch to ${if (ui.layout == ListLayout.Standard) "Compact" else "Standard"} list",
    ) { ui.setLayout(if (ui.layout == ListLayout.Standard) ListLayout.Compact else ListLayout.Standard) }
}

@Composable
internal fun ShelfHeader(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
}

@Composable
internal fun Pill(text: String, container: Color, content: Color) {
    Surface(shape = CircleShape, color = container) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = content, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
    }
}

/** The marks a row can carry: "2 new", "Rewatching", "Caught up", or its status. */
@Composable
internal fun EntryMarks(e: Entry, showStatus: Boolean, original: Entry) {
    val cs = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (e.newCount > 0) Pill("${e.newCount} new", cs.primary, cs.onPrimary)
        if (e.status == EntryStatus.Repeating) Pill(e.status.label(e.media.type), cs.secondaryContainer, cs.onSecondaryContainer)
        if (showStatus || e.status != original.status) Pill(e.status.label(e.media.type), cs.secondaryContainer, cs.onSecondaryContainer)
        else if (e.caughtUp && e.status == EntryStatus.Current) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Check, null, Modifier.size(14.dp), tint = cs.tertiary)
                Text("Caught up", style = MaterialTheme.typography.labelSmall, color = cs.tertiary)
            }
        }
    }
}

@Composable
internal fun ShelfEntryItem(entry: Entry, ui: Ui, showStatus: Boolean) {
    if (Proto.iconFirst) return IconFirstEntryItem(entry, ui, showStatus)
    val e = ui.live(entry)
    val cs = MaterialTheme.colorScheme
    val t = LocalTokens.current
    val canPlusOne = e.status == EntryStatus.Current || e.status == EntryStatus.Repeating || entry.status == EntryStatus.Current
    if (ui.layout == ListLayout.Standard) {
        Surface(onClick = { ui.open(e.media) }, shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Cover(e.media.coverLarge, e.media.color, RoundedCornerShape(t.coverCorner), Modifier.size(72.dp, 104.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(e.media.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(formatLabel(e.media.format), e.media.nextAiringText()).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant,
                    )
                    EntryMarks(e, showStatus, entry)
                    Spacer(Modifier.height(2.dp))
                    e.progressFraction?.let { f ->
                        LinearProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth().height(6.dp), strokeCap = StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {})
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(e.progressText(), style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.weight(1f))
                        e.score?.let {
                            Icon(Icons.Rounded.Star, null, Modifier.size(14.dp), tint = cs.primary)
                            Text(scoreText(it), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 2.dp))
                        }
                    }
                }
                if (canPlusOne) {
                    Spacer(Modifier.width(12.dp))
                    FilledTonalButton(onClick = { ui.plusOne(entry) }, enabled = e.canIncrement, contentPadding = PaddingValues(horizontal = 14.dp)) { Text("+1") }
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(e.progressText(), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        e.score?.let { Text("★ ${scoreText(it)}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
                        EntryMarks(e, showStatus, entry)
                    }
                }
                if (canPlusOne) TextButton(onClick = { ui.plusOne(entry) }, enabled = e.canIncrement) { Text("+1") }
            }
        }
    }
}

@Composable
private fun ShelfAirsTodayCard(item: AirsToday, ui: Ui) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.width(112.dp).clip(MaterialTheme.shapes.medium).clickable { ui.open(item.entry.media) }) {
        Box {
            Cover(item.entry.media.coverLarge, item.entry.media.color, MaterialTheme.shapes.medium, Modifier.size(112.dp, 160.dp))
            Surface(shape = CircleShape, color = if (item.aired) cs.tertiaryContainer else cs.surfaceContainerHighest, modifier = Modifier.padding(6.dp)) {
                Row(Modifier.padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (item.aired) Icon(Icons.Rounded.Check, null, Modifier.size(12.dp), tint = cs.onTertiaryContainer)
                    Text(if (item.aired) "Aired" else clockTime(item.airingAt), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        if (Proto.iconFirst) Box(Modifier.padding(top = 6.dp)) { IconValue(AppIcons.Episodes.off, "${item.episode}", "Episode ${item.episode}", tint = cs.onSurface) }
        else Text("Ep ${item.episode}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
        Text(item.entry.media.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = cs.onSurfaceVariant)
    }
}

@Composable
internal fun ShelfPoster(m: Media, ui: Ui) {
    val t = LocalTokens.current
    val cs = MaterialTheme.colorScheme
    val entry = if (ui.guest) null else ui.entryFor(m)
    Column(Modifier.width(t.posterWidth).clip(MaterialTheme.shapes.medium).clickable { ui.open(m) }) {
        Box {
            Cover(m.coverLarge, m.color, MaterialTheme.shapes.medium, Modifier.width(t.posterWidth).aspectRatio(2f / 3f))
            m.averageScore?.let {
                Surface(shape = MaterialTheme.shapes.small, color = cs.surfaceContainerHighest.copy(alpha = 0.92f), modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)) {
                    Row(Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Star, null, Modifier.size(12.dp), tint = cs.primary)
                        Text("$it%", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 2.dp))
                    }
                }
            }
            entry?.let {
                Surface(shape = CircleShape, color = cs.primary, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                    Text(it.status.label(m.type), style = MaterialTheme.typography.labelSmall, color = cs.onPrimary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                }
            }
        }
        Text(m.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun ShelfChart(row: DiscoverRow, ui: Ui, back: () -> Unit) {
    val t = LocalTokens.current
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            HintIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = back)
            Text(row.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            LayoutToggle(ui)
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(if (ui.layout == ListLayout.Standard) t.standardMinColumn else t.compactMinColumn),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(if (ui.layout == ListLayout.Standard) 12.dp else 0.dp),
        ) {
            itemsIndexed(row.media) { i, m ->
                val entry = if (ui.guest) null else ui.entryFor(m)
                val standard = ui.layout == ListLayout.Standard
                Surface(onClick = { ui.open(m) }, shape = MaterialTheme.shapes.large, color = if (standard) cs.surfaceContainerLow else Color.Transparent) {
                    Row(Modifier.padding(if (standard) 12.dp else 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (row.ranked) Text("#${i + 1}", style = if (standard) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall, color = cs.primary, modifier = Modifier.width(if (standard) 52.dp else 40.dp))
                        Cover(if (standard) m.coverLarge else m.coverMedium, m.color, RoundedCornerShape(if (standard) t.coverCorner else 8.dp), if (standard) Modifier.size(64.dp, 92.dp) else Modifier.size(40.dp, 56.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(m.title, style = if (standard) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall, maxLines = if (standard) 2 else 1, overflow = TextOverflow.Ellipsis)
                            Text(listOfNotNull(formatLabel(m.format), m.seasonYear?.toString(), m.lengthText()).joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                            if (standard) Text(m.genres.take(3).joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, maxLines = 1)
                            entry?.let { Pill(it.status.label(m.type), cs.secondaryContainer, cs.onSecondaryContainer) }
                        }
                        m.averageScore?.let {
                            Icon(Icons.Rounded.Star, null, Modifier.size(16.dp), tint = cs.primary)
                            Text("$it%", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 2.dp))
                        }
                    }
                }
            }
        }
    }
}
