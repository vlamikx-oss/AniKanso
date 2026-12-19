// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 24, round two). Throwaway. The Inbox and its row, and Settings' Notifications section in
// its "off" state (Notifications, ticket 23; ADR-0075). The items are invented over the live titles; the text is ours.

package dev.vlamikx.anikanso.app.desktop.prototype

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private enum class Kind { Airing, Media }

/** A row: the title or name first, then what happened ("Episode 5 aired", "Updated · ‹reason›"). */
private class InboxItem(val kind: Kind, val image: String?, val color: Color?, val title: String, val text: String, val minutesAgo: Int, val unseen: Boolean, val person: Boolean = false)

@Composable
fun InboxScreens(ui: Ui, option: Int, part: Int) {
    when (part) {
        1 -> Column {
            InboxTopBar()
            LoginCardR2(Proto.optionOf(Screen.Login), ui, "Your Inbox", "Log in to see what AniList tells you about the titles you follow.", null)
        }
        2 -> SettingsNotifications(ui)
        else -> Inbox(ui, option)
    }
}

@Composable
private fun InboxTopBar() {
    Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        HintIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = {})
        Text("Inbox", style = MaterialTheme.typography.titleLarge)
    }
}

private fun inboxItems(c: Catalogue): List<InboxItem> {
    val a = c.airing
    val hero = c.heroes.first()
    fun aired(m: Media) = (m.aired ?: 1).let { ep -> if (ep == m.episodes) "Episode $ep aired · Final episode" else "Episode $ep aired" }
    return listOfNotNull(
        a.getOrNull(0)?.let { InboxItem(Kind.Airing, it.coverMedium, it.color, it.title, aired(it), 25, unseen = true) },
        a.getOrNull(3)?.let { InboxItem(Kind.Airing, it.coverMedium, it.color, it.title, aired(it), 140, unseen = true) },
        c.manga.getOrNull(7)?.let { InboxItem(Kind.Media, it.coverMedium, it.color, it.title, "Added to AniList", 300, unseen = true) },
        a.getOrNull(5)?.let { InboxItem(Kind.Media, it.coverMedium, it.color, it.title, "Updated · Episode count changed to 24", 60 * 20, unseen = false) },
        hero.characters.firstOrNull()?.let { InboxItem(Kind.Media, it.character.image, null, it.character.name, "Your edit was accepted", 60 * 30, unseen = false, person = true) },
        c.anime.getOrNull(4)?.let { InboxItem(Kind.Media, it.coverMedium, it.color, it.title, "Merged · Two entries for the same series", 60 * 50, unseen = false) },
        InboxItem(Kind.Media, null, null, "Kanso no Hibi (2027)", "Deleted from AniList · Duplicate entry", 60 * 70, unseen = false),
        a.getOrNull(1)?.let { InboxItem(Kind.Airing, it.coverMedium, it.color, it.title, aired(it), 60 * 26 * 3, unseen = false) },
    )
}

private fun ago(minutes: Int): String = when {
    minutes < 60 -> "${minutes}m"
    minutes < 60 * 24 -> "${minutes / 60}h"
    else -> "${minutes / (60 * 24)}d"
}

@Composable
private fun Inbox(ui: Ui, option: Int) {
    val cs = MaterialTheme.colorScheme
    var filter by remember { mutableIntStateOf(0) }
    val items = remember(ui.catalogue) { inboxItems(ui.catalogue) }.filter { filter == 0 || (filter == 1) == (it.kind == Kind.Airing) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 840.dp)) {
            InboxTopBar()
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Airing", "Media").forEachIndexed { i, label -> FilterChip(selected = filter == i, onClick = { filter = i }, label = { Text(label) }) }
            }
            LazyColumn(
                contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp, start = if (option == 1) 12.dp else 0.dp, end = if (option == 1) 12.dp else 0.dp),
                verticalArrangement = Arrangement.spacedBy(if (option == 1) 8.dp else 0.dp),
            ) {
                items(items) { item ->
                    if (option == 0) {
                        Row(
                            Modifier.fillMaxWidth().background(if (item.unseen) cs.primaryContainer.copy(alpha = 0.35f) else Color.Transparent).clickable {}.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) { InboxRowContent(item) }
                        HorizontalDivider(Modifier.padding(start = 76.dp), color = cs.outlineVariant)
                    } else {
                        Surface(onClick = {}, shape = MaterialTheme.shapes.large, color = if (item.unseen) cs.surfaceContainerHighest else cs.surfaceContainerLow) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) { InboxRowContent(item) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.InboxRowContent(item: InboxItem) {
    val cs = MaterialTheme.colorScheme
    if (item.image != null || item.person) {
        Cover(item.image, item.color, if (item.person) CircleShape else MaterialTheme.shapes.small, if (item.person) Modifier.size(48.dp) else Modifier.size(48.dp, 68.dp))
    } else {
        Box(Modifier.size(48.dp, 68.dp).clip(MaterialTheme.shapes.small).background(cs.surfaceContainerHighest), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.DeleteOutline, null, tint = cs.onSurfaceVariant)
        }
    }
    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
        Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = if (item.unseen) FontWeight.Bold else null, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(item.text, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    Column(horizontalAlignment = Alignment.End) {
        Text(ago(item.minutesAgo), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
        if (item.unseen) Box(Modifier.padding(top = 6.dp).size(8.dp).clip(CircleShape).background(cs.primary))
    }
}

@Composable
private fun SettingsNotifications(ui: Ui) {
    val cs = MaterialTheme.colorScheme
    var airing by remember { mutableStateOf(true) }
    var inbox by remember { mutableStateOf(true) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            HintIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = {})
            Text("Settings", style = MaterialTheme.typography.titleLarge)
        }
        Text("Notifications", style = MaterialTheme.typography.labelLarge, color = cs.primary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        Surface(shape = MaterialTheme.shapes.large, color = cs.errorContainer, modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth()) {
            Row(Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.NotificationsOff, null, tint = cs.onErrorContainer)
                Text("Notifications are off for AniKanso", style = MaterialTheme.typography.bodyMedium, color = cs.onErrorContainer, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                Button(onClick = {}) { Text("Turn on") }
            }
        }
        Spacer(Modifier.height(8.dp))
        SettingSwitch("Airing notifications", "When an episode you watch airs", airing, enabled = false) { airing = it }
        SettingSwitch("Inbox notifications", "When AniList adds something to your Inbox", inbox, enabled = false) { inbox = it }
        Row(Modifier.fillMaxWidth().clickable {}.padding(horizontal = 16.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("More in Android settings", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = cs.onSurfaceVariant)
        }
        GalleryNote("While notifications are off the two switches keep their values but are disabled. The section is for a Viewer only; the desktop has no \"More in Android settings\" row.")
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, on: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(enabled = enabled) { onChange(!on) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = on, onCheckedChange = onChange, enabled = enabled)
    }
}
