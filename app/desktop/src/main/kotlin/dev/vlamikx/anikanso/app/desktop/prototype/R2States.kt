// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 24, round two). Throwaway. The shared states: a failed load with nothing cached, the 429
// countdown, the failed-Sync snackbars, placeholders and empty states (tickets 17, 18, 20).

package dev.vlamikx.anikanso.app.desktop.prototype

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun StatesScreen(ui: Ui, option: Int, part: Int) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Gallery(ui) {
            when (part) {
                0 -> {
                    GalleryItem("Failed load, nothing cached · offline") { StateFrame("Library") { StateMessage(option, Icons.Rounded.WifiOff, "You're offline", null, "Retry") } }
                    GalleryItem("· AniList isn't answering") { StateFrame("Media details") { StateMessage(option, Icons.Rounded.CloudOff, "AniList isn't answering", "It may be down for a moment.", "Retry") } }
                    GalleryItem("· anything else") { StateFrame("Discover") { StateMessage(option, Icons.Rounded.ErrorOutline, "Couldn't load", null, "Retry") } }
                    GalleryItem("A Discover row that failed (in the row)") { FailedRow() }
                    GalleryItem("A failed next page (end of a list)") {
                        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Couldn't load more", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedButton(onClick = {}) { Text("Retry") }
                        }
                    }
                }
                1 -> {
                    GalleryItem("429: the spinner stays, a countdown joins it") { StateFrame("Media details") { Countdown() } }
                    GalleryItem("429 while content shows: nothing changes, no banner") {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ui.catalogue.continueEntries.take(2).forEach { ShelfEntryItem(it, ui, showStatus = false) }
                        }
                    }
                }
                2 -> {
                    listOf(
                        "Couldn't sync. You're offline", "Couldn't sync. AniList isn't answering", "Couldn't sync",
                        "Couldn't refresh", "Removed Frieren · Undo", "Added Dandadan to Planning",
                    ).forEach { text ->
                        val action = when {
                            text.startsWith("Couldn't") -> "Retry"
                            text.startsWith("Removed") || text.startsWith("Added") -> "Undo"
                            else -> null
                        }
                        GalleryItem(if (text.startsWith("Couldn't refresh")) "Discover (no Sync)" else "Snackbar") {
                            Box(Modifier.padding(12.dp)) { SnackbarR2(text.substringBefore(" · "), action) }
                        }
                    }
                }
                3 -> {
                    GalleryItem("Library / Home: placeholder rows, Standard") { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { repeat(3) { PlaceholderStandard() } } }
                    GalleryItem("Placeholder rows, Compact") { Column(Modifier.padding(12.dp)) { repeat(5) { PlaceholderCompact() } } }
                    GalleryItem("Discover: placeholder posters") {
                        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            repeat(3) {
                                Column {
                                    Box(Modifier.size(104.dp, 156.dp).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHighest))
                                    Box(Modifier.padding(top = 8.dp).size(80.dp, 12.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest))
                                }
                            }
                        }
                    }
                }
                else -> {
                    GalleryItem("Library empty") { StateFrame("Library") { StateMessage(option, Icons.Rounded.VideoLibrary, "No anime in your Library yet", null, "Browse Discover") } }
                    GalleryItem("Library search, no match") { StateFrame("Library") { StateMessage(option, Icons.Rounded.SearchOff, "No anime matches ‘mushishi’", null, "Clear") } }
                    GalleryItem("Discover search, no results") { StateFrame("Search") { StateMessage(option, Icons.Rounded.SearchOff, "No results", null, "Clear filters") } }
                    GalleryItem("Seasonal chart") { StateFrame("Winter 2028") { StateMessage(option, Icons.Rounded.SearchOff, "No anime for Winter 2028", null, null) } }
                    GalleryItem("Media details, adult and adult content off") { StateFrame("") { StateMessage(option, Icons.Rounded.VisibilityOff, "Adult content is hidden", null, null) } }
                    GalleryItem("Media details, deleted on AniList") { StateFrame("") { StateMessage(option, Icons.Rounded.ErrorOutline, "Couldn't find this on AniList", "It may have been removed or merged.", null) } }
                    GalleryItem("Stats list with totals but no rows") { StateFrame("Tags") { StateMessage(option, Icons.Rounded.HourglassTop, "Nothing to show yet", null, null) } }
                }
            }
        }
        Spacer(Modifier.height(96.dp))
    }
}

@Composable
private fun StateFrame(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().height(300.dp)) {
        if (title.isNotEmpty()) Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(16.dp))
        Box(Modifier.fillMaxWidth().weight(1f)) { content() }
    }
}

/** The one state component: an icon, the words, an optional line and action. Option 1 centred, option 2 in a card. */
@Composable
fun StateMessage(option: Int, icon: ImageVector, title: String, body: String?, action: String?) {
    val cs = MaterialTheme.colorScheme
    if (option == 0) {
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, null, Modifier.size(40.dp), tint = cs.onSurfaceVariant)
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
            body?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp)) }
            action?.let { Button(onClick = {}, modifier = Modifier.padding(top = 16.dp)) { Text(it) } }
        }
    } else {
        Surface(shape = MaterialTheme.shapes.large, color = cs.surfaceContainer, modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(MaterialTheme.shapes.medium).background(cs.secondaryContainer), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = cs.onSecondaryContainer)
                }
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    body?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
                }
                action?.let { FilledTonalButton(onClick = {}) { Text(it) } }
            }
        }
    }
}

@Composable
private fun Countdown() {
    var left by remember { mutableIntStateOf(42) }
    LaunchedEffect(Unit) { while (true) { delay(1000); left = if (left <= 0) 59 else left - 1 } }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        CircularProgressIndicator()
        Text("AniList asked us to wait · 0:${left.toString().padStart(2, '0')}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 16.dp))
    }
}

@Composable
private fun FailedRow() {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.padding(vertical = 12.dp)) {
        Text("Upcoming next season", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp))
        Surface(shape = MaterialTheme.shapes.medium, color = cs.surfaceContainerLow, modifier = Modifier.padding(16.dp).fillMaxWidth().height(120.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text("You're offline", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                OutlinedButton(onClick = {}, modifier = Modifier.padding(top = 8.dp)) { Text("Retry") }
            }
        }
    }
}

@Composable
fun PlaceholderStandard() {
    val cs = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow) {
        Row(Modifier.padding(12.dp)) {
            Box(Modifier.size(72.dp, 104.dp).clip(MaterialTheme.shapes.small).background(cs.surfaceContainerHighest))
            Column(Modifier.padding(start = 12.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.fillMaxWidth(0.8f).height(14.dp).clip(CircleShape).background(cs.surfaceContainerHighest))
                Box(Modifier.fillMaxWidth(0.4f).height(10.dp).clip(CircleShape).background(cs.surfaceContainerHighest))
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(cs.surfaceContainerHighest))
                Box(Modifier.width(60.dp).height(10.dp).clip(CircleShape).background(cs.surfaceContainerHighest))
            }
        }
    }
}

@Composable
fun PlaceholderCompact() {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.padding(vertical = 6.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp, 56.dp).clip(MaterialTheme.shapes.extraSmall).background(cs.surfaceContainerHighest))
        Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.width(200.dp).height(12.dp).clip(CircleShape).background(cs.surfaceContainerHighest))
            Box(Modifier.width(110.dp).height(10.dp).clip(CircleShape).background(cs.surfaceContainerHighest))
        }
    }
}
