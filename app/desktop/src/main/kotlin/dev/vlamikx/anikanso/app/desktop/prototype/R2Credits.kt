// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 24, round two). Throwaway. "See all" lists and the character, staff and studio pages
// (Media details data, ticket 18). The pages load live once, when this screen first opens, and are never stored.

package dev.vlamikx.anikanso.app.desktop.prototype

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val creditsCache = mutableStateOf<Credits?>(null)

@Composable
fun CreditsScreens(ui: Ui, option: Int, part: Int) {
    when (part) {
        0 -> SeeAllCharacters(ui)
        1 -> SeeAllStaff(ui)
        else -> {
            var error by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(Unit) {
                if (creditsCache.value == null) {
                    try { creditsCache.value = withContext(Dispatchers.IO) { loadCredits(ui.catalogue) } } catch (e: Exception) { error = e.message }
                }
            }
            val credits = creditsCache.value
            when {
                credits == null && error != null -> StateMessage(0, Icons.Rounded.VisibilityOff, "Couldn't load", error, null)
                credits == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                part == 2 -> credits.character?.let { CharacterPageView(ui, option, it) }
                part == 3 -> credits.staff?.let { StaffPageView(ui, option, it) }
                else -> credits.studio?.let { StudioPageView(ui, it) }
            }
        }
    }
}

@Composable
private fun BackBar(title: String, heart: Boolean = false) {
    Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = {}) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        IconButton(onClick = {}) { Icon(Icons.Rounded.MoreVert, "More") }
    }
}

// --- "See all" lists --------------------------------------------------------------------------------------------------

@Composable
private fun SeeAllCharacters(ui: Ui) {
    val hero = ui.catalogue.heroes.first()
    val cs = MaterialTheme.colorScheme
    CoverTheme(hero.media.color) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column {
                BackBar("Characters")
                Text("Voice actor language: Japanese · in Settings", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(340.dp),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(hero.characters) { edge ->
                        // The character at the left, the voice actor mirrored at the right.
                        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                            Row(Modifier.height(96.dp)) {
                                Row(Modifier.weight(1f).clickable { Proto.part[Screen.Credits] = 2 }, verticalAlignment = Alignment.CenterVertically) {
                                    Cover(edge.character.image, hero.media.color, MaterialTheme.shapes.medium, Modifier.padding(8.dp).size(60.dp, 80.dp))
                                    Column(Modifier.padding(end = 4.dp)) {
                                        Text(edge.character.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(roleLabel(edge.role), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                edge.voiceActor?.let { va ->
                                    Row(Modifier.weight(1f).clickable { Proto.part[Screen.Credits] = 3 }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                                        Column(Modifier.weight(1f).padding(start = 4.dp), horizontalAlignment = Alignment.End) {
                                            Text(va.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End)
                                            Text("Japanese", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Cover(va.image, null, MaterialTheme.shapes.medium, Modifier.padding(8.dp).size(60.dp, 80.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeeAllStaff(ui: Ui) {
    val hero = ui.catalogue.heroes.first()
    CoverTheme(hero.media.color) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column {
                BackBar("Staff")
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(340.dp),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(hero.staff) { edge ->
                        Surface(onClick = { Proto.part[Screen.Credits] = 3 }, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Cover(edge.staff.image, null, MaterialTheme.shapes.medium, Modifier.padding(8.dp).size(60.dp, 80.dp))
                                Column(Modifier.padding(end = 12.dp)) {
                                    Text(edge.staff.name, style = MaterialTheme.typography.titleSmall)
                                    Text(edge.role, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- Person pages: a header in two options, Info and Media tabs ------------------------------------------------------

@Composable
private fun PersonHeader(option: Int, ui: Ui, image: String?, name: String, native: String?, extra: String?, favourites: Int) {
    val cs = MaterialTheme.colorScheme
    if (option == 0) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.Top) {
            Cover(image, null, MaterialTheme.shapes.medium, Modifier.shadow(6.dp, MaterialTheme.shapes.medium).size(118.dp, 172.dp))
            Column(Modifier.padding(start = 16.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(name, style = MaterialTheme.typography.headlineSmall)
                native?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant) }
                extra?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                Spacer(Modifier.height(8.dp))
                if (!ui.guest) {
                    Surface(onClick = {}, shape = CircleShape, color = cs.secondaryContainer) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Heart(on = true)
                            Text(compactCount(favourites), style = MaterialTheme.typography.labelLarge, color = cs.onSecondaryContainer, modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                } else {
                    Text("♥ ${compactCount(favourites)}", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                }
            }
        }
    } else {
        Box(Modifier.fillMaxWidth().height(250.dp)) {
            Box(Modifier.fillMaxWidth().height(130.dp).background(cs.secondaryContainer))
            Column(Modifier.align(Alignment.BottomCenter), horizontalAlignment = Alignment.CenterHorizontally) {
                Cover(image, null, CircleShape, Modifier.shadow(8.dp, CircleShape).size(144.dp))
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = MaterialTheme.typography.headlineSmall)
                    if (!ui.guest) IconButton(onClick = {}) { Heart(on = true) }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            native?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant) }
            Text("${compactCount(favourites)} favourites", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
        }
    }
}

@Composable
private fun InfoTab(info: List<Pair<String, String>>, description: String) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            info.forEach { (k, v) ->
                Row {
                    Text(k, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.width(110.dp))
                    Text(v, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (info.isNotEmpty()) HorizontalDivider(color = cs.outlineVariant)
            Description(description)
        }
    }
}

/** AniList's description: markdown flattened, each `~!spoiler!~` behind a "Spoiler" chip that reveals it. */
@Composable
private fun Description(text: String) {
    val cs = MaterialTheme.colorScheme
    val cleaned = text
        .replace(Regex("__(.+?)__"), "$1").replace(Regex("\\*\\*(.+?)\\*\\*"), "$1")
        .replace(Regex("\\[(.+?)]\\((.+?)\\)"), "$1").replace(Regex("<[^>]+>"), "").trim()
    val parts = Regex("~!(.*?)!~", RegexOption.DOT_MATCHES_ALL).let { re ->
        val out = mutableListOf<Pair<String, Boolean>>()
        var last = 0
        re.findAll(cleaned).forEach { m ->
            if (m.range.first > last) out += cleaned.substring(last, m.range.first).trim() to false
            out += m.groupValues[1].trim() to true
            last = m.range.last + 1
        }
        if (last < cleaned.length) out += cleaned.substring(last).trim() to false
        out.filter { it.first.isNotBlank() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        parts.forEach { (part, spoiler) ->
            if (!spoiler) {
                Text(part, style = MaterialTheme.typography.bodyMedium)
            } else {
                var shown by remember(part) { mutableStateOf(false) }
                if (shown) {
                    Text(part, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.clickable { shown = false })
                } else {
                    Surface(onClick = { shown = true }, shape = MaterialTheme.shapes.small, color = cs.tertiaryContainer) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.VisibilityOff, null, Modifier.size(16.dp), tint = cs.onTertiaryContainer)
                            Text("Spoiler", style = MaterialTheme.typography.labelLarge, color = cs.onTertiaryContainer, modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaGrid(ui: Ui, items: List<PersonMedia>, characters: Boolean = false) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(112.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(items) { pm ->
            Column {
                Box {
                    Cover(if (characters) pm.character?.image else pm.media.cover, pm.media.color, MaterialTheme.shapes.medium, Modifier.fillMaxWidth().aspectRatio(2f / 3f))
                    pm.voiceActor?.let { va ->
                        Cover(va.image, null, CircleShape, Modifier.align(Alignment.BottomEnd).padding(6.dp).size(32.dp))
                    }
                }
                Text(if (characters) pm.character?.name.orEmpty() else pm.media.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                Text(
                    if (characters) pm.media.title else listOfNotNull(roleLabel(pm.role), pm.year?.toString()).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PersonPage(ui: Ui, header: @Composable () -> Unit, tabs: List<String>, content: @Composable (Int) -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    val t = LocalTokens.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = t.maxContentWidth)) {
            BackBar("")
            header()
            PrimaryTabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(top = 8.dp)) {
                tabs.forEachIndexed { i, label -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label) }) }
            }
            Box(Modifier.weight(1f).padding(top = 12.dp)) { content(tab) }
        }
    }
}

@Composable
private fun CharacterPageView(ui: Ui, option: Int, p: CharacterPage) {
    PersonPage(
        ui,
        header = { PersonHeader(option, ui, p.person.image, p.person.name, p.native, p.alternative.takeIf { it.isNotEmpty() }?.joinToString(), p.favourites) },
        tabs = listOf("Info", "Media"),
    ) { tab ->
        if (tab == 0) Column(Modifier.androidxScroll()) { InfoTab(p.info, p.description); Spacer(Modifier.height(96.dp)) } else MediaGrid(ui, p.media)
    }
}

@Composable
private fun StaffPageView(ui: Ui, option: Int, p: StaffPage) {
    PersonPage(
        ui,
        header = { PersonHeader(option, ui, p.person.image, p.person.name, p.native, null, p.favourites) },
        tabs = listOf("Info", "Media", "Characters"),
    ) { tab ->
        when (tab) {
            0 -> Column(Modifier.androidxScroll()) { InfoTab(p.info, p.description); Spacer(Modifier.height(96.dp)) }
            1 -> MediaGrid(ui, p.media)
            else -> MediaGrid(ui, p.characters, characters = true)
        }
    }
}

@Composable
private fun StudioPageView(ui: Ui, p: StudioPage) {
    val cs = MaterialTheme.colorScheme
    val t = LocalTokens.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(112.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.widthIn(max = t.maxContentWidth),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    BackBar("")
                    Surface(shape = MaterialTheme.shapes.large, color = cs.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.headlineSmall, color = cs.onSecondaryContainer)
                                Text("Animation studio · ${compactCount(p.favourites)} favourites", style = MaterialTheme.typography.bodySmall, color = cs.onSecondaryContainer.copy(alpha = 0.75f))
                            }
                            if (!ui.guest) Heart(on = false)
                        }
                    }
                }
            }
            items(p.media) { r ->
                Column {
                    Cover(r.cover, r.color, MaterialTheme.shapes.medium, Modifier.fillMaxWidth().aspectRatio(2f / 3f))
                    Text(r.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                    Text(formatLabel(r.format), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun Modifier.androidxScroll(): Modifier = this.then(Modifier.verticalScrollCompat())

@Composable
private fun Modifier.verticalScrollCompat(): Modifier = verticalScroll(rememberScrollState())
