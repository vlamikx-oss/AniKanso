// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 24, round two). Throwaway. Library's search mode, Discover's search with its chip row, the
// person result item, the genre and tag picker and the seasonal chart's bar (Discover 11, Library 20). Filtering is
// over the loaded titles only, in memory.

package dev.vlamikx.anikanso.app.desktop.prototype

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.Theaters
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun SearchScreens(ui: Ui, option: Int, part: Int) {
    when (part) {
        0 -> LibrarySearch(ui, option)
        1 -> DiscoverSearch(ui, option, people = false)
        2 -> DiscoverSearch(ui, option, people = true)
        3 -> PickerOver(ui, option)
        else -> SeasonalBar(ui)
    }
}

/** The field: in the top bar's place (option 1) or a pill search bar under it (option 2). */
@Composable
private fun SearchField(option: Int, query: String, hint: String, onQuery: (String) -> Unit, back: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    if (option == 0) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            HintIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = back)
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text(hint, style = MaterialTheme.typography.titleMedium, color = cs.onSurfaceVariant)
                BasicTextField(query, onQuery, singleLine = true, textStyle = MaterialTheme.typography.titleMedium.copy(color = cs.onSurface), cursorBrush = SolidColor(cs.primary), modifier = Modifier.fillMaxWidth().protoTextField())
            }
            if (query.isNotEmpty()) HintIconButton(Icons.Rounded.Close, "Clear", onClick = { onQuery("") })
        }
        HorizontalDivider(color = cs.outlineVariant)
    } else {
        Surface(shape = CircleShape, color = cs.surfaceContainerHigh, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().height(56.dp)) {
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                HintIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = back)
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant)
                    BasicTextField(query, onQuery, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = cs.onSurface), cursorBrush = SolidColor(cs.primary), modifier = Modifier.fillMaxWidth().protoTextField())
                }
                if (query.isNotEmpty()) HintIconButton(Icons.Rounded.Close, "Clear", onClick = { onQuery("") }) else Icon(Icons.Rounded.Search, null, Modifier.padding(end = 12.dp))
            }
        }
    }
}

/** A filter chip showing its value: "Format: TV ▾" (option 1), or the value alone once set (option 2). */
@Composable
private fun ValueChip(option: Int, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String?, onClick: () -> Unit) {
    val set = value != null
    if (Proto.iconFirst) {
        // Icon-first: unset, the icon and the name; set, the icon and the value, the name in the tooltip.
        Hint(if (set) "$label: $value" else label) {
            FilterChip(
                selected = set,
                onClick = onClick,
                label = { Text(value ?: label, maxLines = 1) },
                leadingIcon = { Icon(icon, null, Modifier.size(18.dp)) },
                trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null, Modifier.size(18.dp)) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer),
            )
        }
        return
    }
    FilterChip(
        selected = set,
        onClick = onClick,
        label = { Text(if (option == 0) (if (set) "$label: $value" else label) else (value ?: label), maxLines = 1) },
        trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null, Modifier.size(18.dp)) },
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer),
    )
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        content()
    }
}

@Composable
private fun LibrarySearch(ui: Ui, option: Int) {
    val t = LocalTokens.current
    var query by remember { mutableStateOf("") }
    var genres by remember { mutableStateOf(setOf<String>()) }
    var picker by remember { mutableStateOf(false) }
    val entries = ui.catalogue.library.filter { it.media.type == MediaType.Anime }
        .filter { query.isBlank() || it.media.title.contains(query, ignoreCase = true) || (it.media.english?.contains(query, ignoreCase = true) ?: false) }
        .filter { genres.isEmpty() || it.media.genres.containsAll(genres) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SearchField(option, query, "Search your anime", { query = it }) { ui.goTo(Screen.Library) }
            ChipRow {
                ValueChip(option, AppIcons.status(EntryStatus.Current).off, "Status", "Watching, Paused") {}
                ValueChip(option, FilterIcons.Format, "Format", null) {}
                ValueChip(option, FilterIcons.Release, "Airing status", null) {}
                ValueChip(option, FilterIcons.Genres, "Genres", genres.takeIf { it.isNotEmpty() }?.joinToString()) { picker = true }
                ValueChip(option, FilterIcons.Year, "Year", null) {}
                TextButton(onClick = { genres = emptySet(); query = "" }) { Text("Clear") }
            }
            if (entries.isEmpty()) {
                StateMessage(Proto.optionOf(Screen.States), Icons.Rounded.Search, "No anime matches ‘$query’", null, "Clear")
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(if (ui.layout == ListLayout.Standard) t.standardMinColumn else t.compactMinColumn),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(if (ui.layout == ListLayout.Standard) 12.dp else 0.dp),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text("${entries.size} in every status", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    items(entries, key = { it.media.id }) { ShelfEntryItem(it, ui, showStatus = true) }
                }
            }
        }
        if (picker) GenrePicker(ui, genresOnly = true, onClose = { picker = false })
    }
}

@Composable
private fun DiscoverSearch(ui: Ui, option: Int, people: Boolean) {
    val t = LocalTokens.current
    val cs = MaterialTheme.colorScheme
    var query by remember(people) { mutableStateOf(if (people) "Kana" else "") }
    var type by remember(people) { mutableIntStateOf(if (people) 3 else 0) }
    var picker by remember { mutableStateOf(false) }
    val types = listOf("Anime", "Manga", "Characters", "Staff", "Studios")
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SearchField(option, query, "Search anime, manga, characters, staff", { query = it }) { ui.goTo(Screen.Discover) }
            ChipRow {
                types.forEachIndexed { i, label ->
                    FilterChip(selected = type == i, onClick = { type = i }, label = { Text(label) }, leadingIcon = if (type == i) { { Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)) } } else null)
                }
            }
            if (type < 2) {
                ChipRow {
                    ValueChip(option, FilterIcons.Sort, "Sort", if (query.isBlank()) "Popularity" else "Relevance") {}
                    ValueChip(option, FilterIcons.Format, "Format", "TV") {}
                    ValueChip(option, FilterIcons.Release, "Status", null) {}
                    ValueChip(option, FilterIcons.Year, "Year", "2020–2026") {}
                    ValueChip(option, FilterIcons.Genres, "Genres & tags", "Action, −Ecchi") { picker = true }
                    ValueChip(option, FilterIcons.Country, "Country", null) {}
                    if (!ui.guest) ValueChip(option, FilterIcons.InLibrary, "In my Library", "Hide") {}
                    TextButton(onClick = {}) { Text("Clear") }
                }
            }
            val people = type >= 2
            if (people) {
                val list: List<Pair<String, String?>> = when (type) {
                    2 -> ui.catalogue.heroes.flatMap { it.characters }.map { it.character.name to it.character.image }
                    3 -> ui.catalogue.heroes.flatMap { it.staff }.distinctBy { it.staff.id }.map { it.staff.name to it.staff.image }
                    else -> ui.catalogue.anime.mapNotNull { it.studio }.distinct().map { it to null }
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(if (type == 4) 340.dp else 104.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(if (type == 4) 0.dp else 16.dp),
                ) {
                    items(list) { (name, image) -> PersonResult(name, image, studio = type == 4) { Proto.part[Screen.Credits] = if (type == 2) 2 else if (type == 3) 3 else 4; ui.goTo(Screen.Credits) } }
                }
            } else {
                val results = (if (type == 0) ui.catalogue.anime + ui.catalogue.airing else ui.catalogue.manga)
                    .filter { query.isBlank() || it.title.contains(query, ignoreCase = true) }.distinctBy { it.id }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(if (ui.layout == ListLayout.Standard) t.standardMinColumn else t.compactMinColumn),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(if (ui.layout == ListLayout.Standard) 12.dp else 0.dp),
                ) {
                    items(results) { m -> MediaResult(m, ui) }
                }
            }
        }
        if (picker) GenrePicker(ui, genresOnly = false, onClose = { picker = false })
    }
}

/** The person result item: image and name; studios the name alone. */
@Composable
private fun PersonResult(name: String, image: String?, studio: Boolean, onClick: () -> Unit) {
    if (studio) {
        Column(Modifier.clickable(onClick = onClick)) {
            Text(name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    } else {
        Column(Modifier.clickable(onClick = onClick)) {
            Cover(image, null, MaterialTheme.shapes.medium, Modifier.fillMaxWidth().height(140.dp))
            Text(name, style = MaterialTheme.typography.labelLarge, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

/** The card for media not in the Library, as round one drew it in charts. */
@Composable
private fun MediaResult(m: Media, ui: Ui) {
    val cs = MaterialTheme.colorScheme
    val t = LocalTokens.current
    val standard = ui.layout == ListLayout.Standard
    val entry = if (ui.guest) null else ui.entryFor(m)
    Surface(onClick = { ui.open(m) }, shape = MaterialTheme.shapes.large, color = if (standard) cs.surfaceContainerLow else Color.Transparent) {
        Row(Modifier.padding(if (standard) 12.dp else 6.dp), verticalAlignment = Alignment.CenterVertically) {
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

// --- The genre and tag picker: a sheet on phones, a dialog on wide windows -------------------------------------------

private enum class Pick { Include, Exclude }

@Composable
private fun PickerOver(ui: Ui, option: Int) {
    Box(Modifier.fillMaxSize()) {
        WithNavigation(Variant.F, ui, Screen.Discover) { DiscoverSearch(ui, option, people = false) }
        GenrePicker(ui, genresOnly = false, onClose = {})
    }
}

@Composable
private fun GenrePicker(ui: Ui, genresOnly: Boolean, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val picks = remember { mutableStateMapOf("Action" to Pick.Include, "Ecchi" to Pick.Exclude) }
    var tab by remember { mutableIntStateOf(0) }
    var filter by remember { mutableStateOf("") }
    val genres = remember(ui.catalogue) { (ui.catalogue.anime + ui.catalogue.manga + ui.catalogue.airing).flatMap { it.genres }.distinct().sorted() }
    val tags = remember(ui.catalogue) { (ui.catalogue.anime + ui.catalogue.manga + ui.catalogue.airing).flatMap { m -> m.tags.filter { !it.spoiler }.map { it.name } }.distinct().sorted() }
    val content: @Composable () -> Unit = {
        Column(Modifier.padding(bottom = 8.dp)) {
            Row(Modifier.padding(start = 24.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (genresOnly) "Genres" else "Genres & tags", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = { picks.clear() }) { Text("Clear") }
                if (ui.wide) TextButton(onClick = onClose) { Text("Done") }
            }
            if (!genresOnly) {
                SecondaryTabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
                    Tab(tab == 0, { tab = 0 }, text = { Text("Genres") })
                    Tab(tab == 1, { tab = 1 }, text = { Text("Tags") })
                }
            }
            Surface(shape = CircleShape, color = cs.surfaceContainerHighest, modifier = Modifier.padding(16.dp).fillMaxWidth().height(44.dp)) {
                Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Search, null, Modifier.size(20.dp), tint = cs.onSurfaceVariant)
                    Box(Modifier.weight(1f).padding(start = 10.dp)) {
                        if (filter.isEmpty()) Text("Filter ${if (tab == 0) "genres" else "tags"}", color = cs.onSurfaceVariant)
                        BasicTextField(filter, { filter = it }, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = cs.onSurface), cursorBrush = SolidColor(cs.primary), modifier = Modifier.fillMaxWidth().protoTextField())
                    }
                }
            }
            Text("Tap: include → exclude → off", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp))
            FlowRow(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp).verticalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                (if (tab == 0) genres else tags).filter { it.contains(filter, ignoreCase = true) }.forEach { name ->
                    val p = picks[name]
                    FilterChip(
                        selected = p != null,
                        onClick = {
                            when (p) {
                                null -> picks[name] = Pick.Include
                                Pick.Include -> if (genresOnly) picks.remove(name) else picks[name] = Pick.Exclude
                                Pick.Exclude -> picks.remove(name)
                            }
                        },
                        label = { Text(name) },
                        leadingIcon = when (p) {
                            Pick.Include -> { { Icon(Icons.Rounded.Add, "Included", Modifier.size(18.dp)) } }
                            Pick.Exclude -> { { Icon(Icons.Rounded.Remove, "Excluded", Modifier.size(18.dp)) } }
                            null -> null
                        },
                        colors = if (p == Pick.Exclude) {
                            FilterChipDefaults.filterChipColors(selectedContainerColor = cs.errorContainer, selectedLabelColor = cs.onErrorContainer, selectedLeadingIconColor = cs.onErrorContainer)
                        } else {
                            FilterChipDefaults.filterChipColors(selectedContainerColor = cs.secondaryContainer)
                        },
                    )
                }
            }
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f)).clickable(onClick = onClose))
    if (ui.wide) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = cs.surfaceContainerHigh, modifier = Modifier.widthIn(max = 560.dp).fillMaxHeight(0.75f).padding(24.dp)) { content() }
        }
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Surface(shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth().fillMaxHeight(0.8f)) {
                Column {
                    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(32.dp, 4.dp).clip(CircleShape).background(cs.onSurfaceVariant.copy(alpha = 0.4f)))
                    }
                    content()
                }
            }
        }
    }
}

// --- The seasonal chart's bar ---------------------------------------------------------------------------------------

@Composable
private fun SeasonalBar(ui: Ui) {
    val cs = MaterialTheme.colorScheme
    val t = LocalTokens.current
    val seasons = listOf("Winter", "Spring", "Summer", "Fall")
    var index by remember { mutableIntStateOf(2026 * 4 + 3) }
    var pickerOpen by remember { mutableStateOf(false) }
    val formats = listOf("TV", "TV Short", "Movie", "OVA", "ONA", "Special")
    val on = remember { mutableStateMapOf<String, Boolean>().apply { formats.forEach { put(it, true) } } }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                HintIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = { ui.goTo(Screen.Discover) })
                HintIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous season", onClick = { index-- })
                Surface(onClick = { pickerOpen = true }, shape = CircleShape, color = cs.secondaryContainer) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${seasons[index % 4]} ${index / 4}", style = MaterialTheme.typography.titleMedium, color = cs.onSecondaryContainer)
                        Icon(Icons.Rounded.ArrowDropDown, null, tint = cs.onSecondaryContainer)
                    }
                }
                IconButton(onClick = { index++ }, enabled = index < 2027 * 4 + 3) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next season") }
                Spacer(Modifier.weight(1f))
                LayoutToggle(ui)
            }
            ChipRow {
                formats.forEach { f -> FilterChip(selected = on[f] == true, onClick = { on[f] = on[f] != true }, label = { Text(f) }) }
                ValueChip(0, FilterIcons.Sort, "Sort", "Popularity") {}
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(if (ui.layout == ListLayout.Standard) t.standardMinColumn else t.compactMinColumn),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(if (ui.layout == ListLayout.Standard) 12.dp else 0.dp),
            ) {
                items(ui.catalogue.airing.filter { on[formatLabel(it.format).replace("TV short", "TV Short")] != false }) { MediaResult(it, ui) }
            }
        }
        if (pickerOpen) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f)).clickable { pickerOpen = false }, contentAlignment = Alignment.Center) {
                Surface(shape = MaterialTheme.shapes.extraLarge, color = cs.surfaceContainerHigh, modifier = Modifier.width(320.dp)) {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("Season", style = MaterialTheme.typography.headlineSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            seasons.forEachIndexed { i, s -> FilterChip(selected = index % 4 == i, onClick = { index = (index / 4) * 4 + i }, label = { Text(s) }) }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            HintIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Earlier year", onClick = { index -= 4 })
                            Text("${index / 4}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            HintIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Later year", onClick = { index += 4 })
                        }
                        Text("1940 to next year", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton(onClick = { pickerOpen = false }) { Text("Done") } }
                    }
                }
            }
        }
    }
}

/** The filter chips' icons (icon-first). */
object FilterIcons {
    val Sort = Icons.AutoMirrored.Rounded.Sort
    val Format = androidx.compose.material.icons.Icons.Outlined.Theaters
    val Release = androidx.compose.material.icons.Icons.Outlined.LiveTv
    val Genres = androidx.compose.material.icons.Icons.Outlined.Sell
    val Year = androidx.compose.material.icons.Icons.Outlined.DateRange
    val Country = androidx.compose.material.icons.Icons.Outlined.Public
    val InLibrary = androidx.compose.material.icons.Icons.Outlined.VideoLibrary
}
