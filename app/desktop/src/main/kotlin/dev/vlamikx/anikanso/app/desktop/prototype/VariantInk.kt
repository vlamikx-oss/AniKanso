// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 13, Design language). Throwaway.
// Variant B, "Ink": quiet lists on neutral surfaces, serif titles, hairlines instead of cards. The ensō ring is both
// the progress and the +1 button; Compact is text only, its progress the line under the row. Media details has no
// banner: the cover colour is an accent, not a theme.

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.vlamikx.anikanso.app.desktop.prototype

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewHeadline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object InkScreens : VariantScreens {

    @Composable
    override fun Home(ui: Ui) {
        val t = LocalTokens.current
        Column(Modifier.fillMaxSize()) {
            InkTopBar("Home", ui) {
                if (!ui.guest) IconButton(onClick = {}) { Icon(Icons.Outlined.Notifications, "Notifications, 3 unread") }
            }
            if (ui.guest) {
                LoginCard("Your shows, ready to continue", "Log in to see what's next in your Library and what airs today.", "Browse Discover", { ui.goTo(Screen.Discover) })
                return@Column
            }
            val cont = remember(ui.catalogue) { ui.catalogue.continueEntries }
            val today = ui.catalogue.airsToday
            LazyVerticalGrid(
                columns = GridCells.Adaptive(if (ui.layout == ListLayout.Standard) t.standardMinColumn else t.compactMinColumn),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                if (today.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) { InkSectionLabel("Airs today") }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            items(today) { InkAirsTodayCard(it, ui) }
                        }
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) { InkSectionLabel("Continue") }
                itemsIndexed(cont, key = { _, e -> e.media.id }) { _, e -> InkEntryItem(e, ui, showStatus = false) }
            }
        }
    }

    @Composable
    override fun Library(ui: Ui) {
        val t = LocalTokens.current
        var type by remember { mutableStateOf(MediaType.Anime) }
        var tabIndex by remember(type) { mutableIntStateOf(0) }
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().height(64.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                InkTypeSwitch(type) { type = it }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = {}) { Icon(Icons.Rounded.Search, "Search") }
                IconButton(onClick = {}) { Icon(Icons.AutoMirrored.Rounded.Sort, "Sort") }
                InkLayoutToggle(ui)
            }
            if (ui.guest) {
                LoginCard("Your Library", "Track what you watch and read, and keep your AniList lists with you, even offline.", null, {})
                return@Column
            }
            InkPending(ui)
            val tabs = libraryTabs(ui, type)
            val selected = tabIndex.coerceIn(tabs.indices)
            SecondaryScrollableTabRow(selectedTabIndex = selected, edgePadding = 16.dp, containerColor = MaterialTheme.colorScheme.background, divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp) }) {
                tabs.forEachIndexed { i, tab ->
                    Tab(selected = i == selected, onClick = { tabIndex = i }, text = {
                        Text(buildAnnotatedString {
                            append(tab.label)
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)) { append("  ${tab.count}") }
                        })
                    })
                }
            }
            val tab = tabs[selected]
            LazyVerticalGrid(
                columns = GridCells.Adaptive(if (ui.layout == ListLayout.Standard) t.standardMinColumn else t.compactMinColumn),
                contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
            ) {
                itemsIndexed(tab.entries, key = { _, e -> e.media.id }) { _, e -> InkEntryItem(e, ui, showStatus = tab.customList) }
            }
        }
    }

    @Composable
    override fun Discover(ui: Ui) {
        var type by remember { mutableStateOf(MediaType.Anime) }
        var chart by remember { mutableStateOf<DiscoverRow?>(null) }
        chart?.let { row -> return InkChart(row, ui) { chart = null } }
        val t = LocalTokens.current
        val cs = MaterialTheme.colorScheme
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Discover", style = MaterialTheme.typography.headlineMedium)
                    Column {
                        Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Search, null, tint = cs.onSurfaceVariant)
                            Text("Search anime, manga, characters, staff", Modifier.padding(start = 12.dp), color = cs.onSurfaceVariant)
                        }
                        HorizontalDivider(color = cs.onSurface, thickness = 1.dp)
                    }
                    InkTypeSwitch(type) { type = it }
                }
            }
            items(discoverRows(ui.catalogue, type)) { row ->
                Column(Modifier.padding(bottom = 24.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(row.title.uppercase(), style = MaterialTheme.typography.labelLarge, letterSpacing = 1.6.sp, modifier = Modifier.weight(1f))
                        Text("SEE ALL →", style = MaterialTheme.typography.labelSmall, color = cs.primary, modifier = Modifier.clickable { chart = row }.padding(6.dp))
                    }
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(row.media.take(15)) { m -> InkPoster(m, ui) }
                        item {
                            Box(
                                Modifier.width(t.posterWidth).aspectRatio(2f / 3f).clip(RoundedCornerShape(t.coverCorner))
                                    .border(1.dp, cs.outlineVariant, RoundedCornerShape(t.coverCorner)).clickable { chart = row },
                                contentAlignment = Alignment.Center,
                            ) { Text("See all →", style = MaterialTheme.typography.labelLarge, color = cs.primary) }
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
                        Row(Modifier.fillMaxWidth().padding(4.dp)) {
                            IconButton(onClick = ui.back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = {}) { Icon(Icons.Rounded.MoreVert, "More") }
                        }
                        Row(Modifier.padding(horizontal = 20.dp)) {
                            Cover(media.coverXL, media.color, RoundedCornerShape(t.coverCorner), Modifier.size(128.dp, 184.dp))
                            Column(Modifier.padding(start = 18.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(media.title, style = MaterialTheme.typography.headlineSmall, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                media.native?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) }
                                Spacer(Modifier.height(6.dp))
                                Text(media.metaLine().uppercase(), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                media.studio?.let { Text(it.uppercase(), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant) }
                            }
                        }
                        // The cover colour's one mark on the page.
                        Box(Modifier.padding(start = 20.dp, top = 20.dp).width(56.dp).height(3.dp).background(cs.primary))
                        Spacer(Modifier.height(16.dp))
                        InkEntryRow(media, entry, ui)
                        // The stat strip: numbers between hairlines.
                        Row(Modifier.horizontalScroll(rememberScrollState()).height(IntrinsicSize.Min).padding(vertical = 16.dp, horizontal = 8.dp)) {
                            statItems(media).forEachIndexed { i, (value, label) ->
                                if (i > 0) VerticalDivider(Modifier.fillMaxHeight(), color = cs.outlineVariant, thickness = 0.5.dp)
                                Column(Modifier.padding(horizontal = 14.dp)) {
                                    Text(value, style = MaterialTheme.typography.titleLarge)
                                    Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                }
                            }
                        }
                        HorizontalDivider(color = cs.outlineVariant, thickness = 0.5.dp)
                        Spacer(Modifier.height(20.dp))
                        DetailsSections(media, details, InkSectionStyle(), ui)
                    }
                }
            }
        }
    }
}

@Composable
private fun InkSectionStyle(): SectionStyle {
    val cs = MaterialTheme.colorScheme
    val t = LocalTokens.current
    return SectionStyle(
        header = { title, seeAll ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title.uppercase(), style = MaterialTheme.typography.labelLarge, letterSpacing = 1.6.sp, modifier = Modifier.weight(1f))
                if (seeAll) Text("SEE ALL →", style = MaterialTheme.typography.labelSmall, color = cs.primary)
            }
        },
        container = { content ->
            Column {
                content()
                Spacer(Modifier.height(20.dp))
                HorizontalDivider(color = cs.outlineVariant, thickness = 0.5.dp)
            }
        },
        chip = { text, emphasized ->
            Text(
                text,
                style = MaterialTheme.typography.labelMedium,
                color = if (emphasized) cs.primary else cs.onSurface,
                modifier = Modifier.border(1.dp, if (emphasized) cs.primary else cs.outlineVariant, RoundedCornerShape(2.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        },
        characterShape = RoundedCornerShape(t.coverCorner),
        posterShape = RoundedCornerShape(t.coverCorner),
        barCorner = 0.dp,
        barWidth = 0.35f,
        horizontalPadding = 20.dp,
    )
}

@Composable
private fun InkTopBar(title: String, ui: Ui, actions: @Composable () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            actions()
        }
        InkPending(ui)
    }
}

@Composable
private fun InkPending(ui: Ui) {
    if (ui.pending == 0) return
    Text(
        "${ui.pending} ${if (ui.pending == 1) "change" else "changes"} waiting to sync".uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
    )
}

/** "Anime  Manga" as two serif words: the selected one in ink, the other faded. */
@Composable
private fun InkTypeSwitch(type: MediaType, onType: (MediaType) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Bottom) {
        MediaType.entries.forEach { mt ->
            Text(
                mt.name,
                style = MaterialTheme.typography.headlineSmall,
                color = if (mt == type) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                modifier = Modifier.clickable { onType(mt) },
            )
        }
    }
}

@Composable
private fun InkLayoutToggle(ui: Ui) {
    IconButton(onClick = { ui.setLayout(if (ui.layout == ListLayout.Standard) ListLayout.Compact else ListLayout.Standard) }) {
        Icon(if (ui.layout == ListLayout.Standard) Icons.Rounded.ViewHeadline else Icons.Rounded.ViewAgenda, "Switch layout")
    }
}

@Composable
private fun InkSectionLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        letterSpacing = 1.6.sp,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 10.dp),
    )
}

/** The ensō as progress and +1 at once: tap it to add an episode. A small "+1" sits on it while it can. */
@Composable
internal fun EnsoPlusOne(e: Entry, onPlusOne: (() -> Unit)?, size: androidx.compose.ui.unit.Dp = 56.dp, small: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    val active = onPlusOne != null && e.canIncrement
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Box(Modifier.matchParentSize().clip(CircleShape).then(if (active) Modifier.clickable { onPlusOne?.invoke() } else Modifier))
        EnsoRing(
            fraction = e.progressFraction,
            color = if (active || onPlusOne == null) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.6f),
            track = cs.outlineVariant.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxSize(),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${e.progress}", style = if (small) MaterialTheme.typography.labelSmall else MaterialTheme.typography.titleSmall, fontFamily = FontFamily.Serif, maxLines = 1)
            if (!small) e.media.total?.let { Text("/$it", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = cs.onSurfaceVariant, lineHeight = 9.sp) }
        }
        if (active) {
            Text(
                "+1",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onPrimary,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-2).dp).clip(CircleShape).background(cs.primary).padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun InkEntryItem(entry: Entry, ui: Ui, showStatus: Boolean) {
    val e = ui.live(entry)
    val cs = MaterialTheme.colorScheme
    val t = LocalTokens.current
    val canPlusOne = e.status == EntryStatus.Current || e.status == EntryStatus.Repeating || entry.status == EntryStatus.Current
    val marks = buildList {
        if (e.status == EntryStatus.Repeating) add(e.status.label(e.media.type))
        if (showStatus || e.status != entry.status) add(e.status.label(e.media.type))
        else if (e.caughtUp && e.status == EntryStatus.Current) add("Caught up")
    }
    if (ui.layout == ListLayout.Standard) {
        Column(Modifier.clickable { ui.open(e.media) }) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Cover(e.media.coverLarge, e.media.color, RoundedCornerShape(t.coverCorner), Modifier.size(52.dp, 74.dp))
                Column(Modifier.padding(horizontal = 14.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(e.media.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        buildAnnotatedString {
                            append(listOfNotNull(formatLabel(e.media.format), e.media.nextAiringText()).joinToString(" · ").uppercase())
                            if (e.newCount > 0) withStyle(SpanStyle(color = cs.primary)) { append("  ·  ${e.newCount} NEW") }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        e.score?.let { Text("Score ${scoreText(it)}", style = MaterialTheme.typography.labelMedium) }
                        marks.forEach { Text(it.uppercase(), style = MaterialTheme.typography.labelSmall, color = cs.tertiary) }
                    }
                }
                if (e.status != EntryStatus.Planning) EnsoPlusOne(e, if (canPlusOne) ({ ui.plusOne(entry) }) else null)
            }
            HorizontalDivider(Modifier.padding(start = 82.dp), color = cs.outlineVariant, thickness = 0.5.dp)
        }
    } else {
        // Compact: no cover; the row's progress is the line under it.
        Column(Modifier.clickable { ui.open(e.media) }) {
            Row(Modifier.padding(start = 16.dp, end = 4.dp).height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(e.media.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (e.newCount > 0) Text("${e.newCount} new", style = MaterialTheme.typography.labelSmall, color = cs.primary, modifier = Modifier.padding(start = 8.dp))
                marks.firstOrNull()?.let { Text(it.uppercase(), style = MaterialTheme.typography.labelSmall, color = cs.tertiary, modifier = Modifier.padding(start = 8.dp)) }
                Text(e.progressShort(), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 10.dp))
                if (canPlusOne) {
                    TextButton(onClick = { ui.plusOne(entry) }, enabled = e.canIncrement, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("+1") }
                } else {
                    Spacer(Modifier.width(12.dp))
                }
            }
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(2.dp)) {
                Box(Modifier.fillMaxWidth().height(0.5.dp).align(Alignment.BottomStart).background(cs.outlineVariant))
                e.progressFraction?.let { f -> Box(Modifier.fillMaxWidth(f).height(2.dp).background(cs.primary)) }
            }
        }
    }
}

@Composable
private fun InkAirsTodayCard(item: AirsToday, ui: Ui) {
    val cs = MaterialTheme.colorScheme
    val t = LocalTokens.current
    Column(Modifier.width(92.dp).clickable { ui.open(item.entry.media) }) {
        Text(
            if (item.aired) "Aired" else clockTime(item.airingAt),
            style = MaterialTheme.typography.titleMedium,
            fontFamily = FontFamily.Serif,
            color = if (item.aired) cs.onSurfaceVariant else cs.onSurface,
        )
        Cover(item.entry.media.coverLarge, item.entry.media.color, RoundedCornerShape(t.coverCorner), Modifier.padding(top = 6.dp).size(92.dp, 132.dp))
        Text("EP ${item.episode}", style = MaterialTheme.typography.labelSmall, color = cs.primary, modifier = Modifier.padding(top = 6.dp))
        Text(item.entry.media.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun InkPoster(m: Media, ui: Ui) {
    val t = LocalTokens.current
    val cs = MaterialTheme.colorScheme
    val entry = if (ui.guest) null else ui.entryFor(m)
    Column(Modifier.width(t.posterWidth).clickable { ui.open(m) }) {
        Cover(m.coverLarge, m.color, RoundedCornerShape(t.coverCorner), Modifier.width(t.posterWidth).aspectRatio(2f / 3f))
        Text(m.title, style = MaterialTheme.typography.bodySmall, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            m.averageScore?.let { Text("$it", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Serif) }
            entry?.let { Text("● ${it.status.label(m.type).uppercase()}", style = MaterialTheme.typography.labelSmall, color = cs.primary) }
        }
    }
}

@Composable
private fun InkEntryRow(media: Media, entry: Entry?, ui: Ui) {
    val cs = MaterialTheme.colorScheme
    Column {
        HorizontalDivider(color = cs.outlineVariant, thickness = 0.5.dp)
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            when {
                ui.guest -> {
                    Text("Log in to track this", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(start = 8.dp))
                    TextButton(onClick = {}) { Text("Log in with AniList") }
                }
                entry == null -> OutlinedButton(onClick = {}, shape = RoundedCornerShape(4.dp), modifier = Modifier.fillMaxWidth()) { Text("Add to Planning") }
                else -> {
                    TextButton(onClick = {}) { Text(entry.status.label(media.type).uppercase() + "  ▾", letterSpacing = 1.2.sp) }
                    Spacer(Modifier.weight(1f))
                    val current = entry.status == EntryStatus.Current || entry.status == EntryStatus.Repeating
                    EnsoPlusOne(entry, if (current) ({ ui.plusOne(entry) }) else null, size = 48.dp)
                    Text(entry.progressText(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 10.dp))
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 8.dp)) {
                        Text(entry.score?.let(::scoreText) ?: "—", style = MaterialTheme.typography.titleLarge)
                        Text("SCORE", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
        HorizontalDivider(color = cs.outlineVariant, thickness = 0.5.dp)
    }
}

@Composable
private fun InkChart(row: DiscoverRow, ui: Ui, back: () -> Unit) {
    val t = LocalTokens.current
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Text(row.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            InkLayoutToggle(ui)
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(if (ui.layout == ListLayout.Standard) t.standardMinColumn else t.compactMinColumn),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            itemsIndexed(row.media) { i, m ->
                val entry = if (ui.guest) null else ui.entryFor(m)
                val standard = ui.layout == ListLayout.Standard
                Column(Modifier.clickable { ui.open(m) }) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = if (standard) 10.dp else 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (row.ranked) {
                            Text("${i + 1}", style = if (standard) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleLarge, textAlign = TextAlign.End, modifier = Modifier.width(if (standard) 56.dp else 36.dp).padding(end = 12.dp))
                        }
                        if (standard) Cover(m.coverMedium, m.color, RoundedCornerShape(t.coverCorner), Modifier.size(44.dp, 64.dp).padding(end = 0.dp))
                        Column(Modifier.weight(1f).padding(start = if (standard) 14.dp else 0.dp)) {
                            Text(m.title, style = if (standard) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge, maxLines = if (standard) 2 else 1, overflow = TextOverflow.Ellipsis)
                            if (standard) Text(listOfNotNull(formatLabel(m.format), m.seasonYear?.toString(), m.lengthText()).joinToString(" · ").uppercase(), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            entry?.let { Text("● ${it.status.label(m.type).uppercase()}", style = MaterialTheme.typography.labelSmall, color = cs.primary) }
                        }
                        m.averageScore?.let { Text("$it", style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Serif) }
                    }
                    HorizontalDivider(Modifier.padding(start = 16.dp), color = cs.outlineVariant, thickness = 0.5.dp)
                }
            }
        }
    }
}
