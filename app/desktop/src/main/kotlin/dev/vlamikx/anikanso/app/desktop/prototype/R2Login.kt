// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 24, round two). Throwaway. The login card, the lapsed banner and `LoginKey`
// (Login and the session, ticket 14; ADR-0069).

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun LoginScreens(ui: Ui, option: Int, part: Int) {
    when (part) {
        0 -> CardUses(ui, option)
        1 -> LapsedUses(ui, option)
        2 -> LoginAndroid(ui)
        3 -> LoginDesktop(ui)
        else -> DifferentUser(ui)
    }
}

/** The shared login card, `core:designsystem`: a title, one line, "Log in with AniList" and an optional second action. */
@Composable
fun LoginCardR2(option: Int, ui: Ui, title: String, body: String, secondary: String?, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    when (option) {
        0 -> Column(
            modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Button(onClick = {}) { Text("Log in with AniList") }
            if (secondary != null) TextButton(onClick = {}) { Text(secondary) }
        }
        1 -> Surface(shape = MaterialTheme.shapes.large, color = cs.surfaceContainer, modifier = modifier.padding(12.dp).fillMaxWidth()) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(48.dp).clip(MaterialTheme.shapes.medium).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Person, null, tint = cs.onPrimaryContainer)
                }
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(body, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {}) { Text("Log in with AniList") }
                    if (secondary != null) OutlinedButton(onClick = {}) { Text(secondary) }
                }
            }
        }
        else -> Column(modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // A fan of trending covers above the words.
            val covers = ui.catalogue.airing.take(5)
            Box(Modifier.height(180.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                covers.forEachIndexed { i, m ->
                    val k = i - 2
                    Cover(
                        m.coverLarge, m.color, MaterialTheme.shapes.medium,
                        Modifier.offset(x = (k * 56).dp, y = (kotlin.math.abs(k) * 10).dp).rotate(k * 7f)
                            .shadow(8.dp, MaterialTheme.shapes.medium).size(96.dp, 138.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp))
            Button(onClick = {}) { Text("Log in with AniList") }
            if (secondary != null) TextButton(onClick = {}) { Text(secondary) }
        }
    }
}

/** "AniList logged you out. Log in to sync your changes" · "Log in": quiet, on Home, Library and Profile. */
@Composable
fun LapsedBanner(option: Int) {
    val cs = MaterialTheme.colorScheme
    when (option) {
        0 -> Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Sync, null, Modifier.size(18.dp), tint = cs.onSurfaceVariant)
            Text("AniList logged you out. Log in to sync your changes", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
            TextButton(onClick = {}) { Text("Log in") }
        }
        1 -> Surface(shape = MaterialTheme.shapes.large, color = cs.secondaryContainer, modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth()) {
            Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("AniList logged you out. Log in to sync your changes", style = MaterialTheme.typography.bodyMedium, color = cs.onSecondaryContainer, modifier = Modifier.weight(1f))
                FilledTonalButton(onClick = {}) { Text("Log in") }
            }
        }
        else -> Row(Modifier.fillMaxWidth().background(cs.surfaceContainerHigh).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("AniList logged you out. Log in to sync your changes", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
            TextButton(onClick = {}) { Text("Log in") }
        }
    }
}

@Composable
private fun CardUses(ui: Ui, option: Int) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Gallery(ui) {
            GalleryItem("Home · Guest") {
                Column {
                    ShelfTopBar("Home", ui, bell = false)
                    LoginCardR2(option, ui, "Your shows, ready to continue", "Log in to see what's next in your Library and what airs today.", "Browse Discover")
                }
            }
            GalleryItem("Library · Guest") {
                LoginCardR2(option, ui, "Your Library", "Track what you watch and read, and keep your AniList lists with you, even offline.", null)
            }
            GalleryItem("Profile · Guest") {
                LoginCardR2(option, ui, "Your profile", "Log in to see your stats and favourites from AniList.", null)
            }
            GalleryItem("Viewer-only screen reached without a Viewer (Stats, Favourites, Inbox, the sheet)") {
                Column {
                    Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {}) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                        Text("Inbox", style = MaterialTheme.typography.titleLarge)
                    }
                    LoginCardR2(option, ui, "Your Inbox", "Log in to see what AniList tells you about the titles you follow.", null)
                }
            }
            GalleryItem("Settings → Account · Guest") {
                SettingsAccountGuest(option, ui)
            }
            GalleryItem("Media details · Guest's entry card") {
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.padding(12.dp).fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Log in to track this", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Button(onClick = {}) { Text("Log in") }
                    }
                }
            }
        }
        Spacer(Modifier.height(96.dp))
    }
}

@Composable
private fun SettingsAccountGuest(option: Int, ui: Ui) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.padding(vertical = 12.dp)) {
        Text("Account", style = MaterialTheme.typography.labelLarge, color = cs.primary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        if (option == 0) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Not logged in", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Button(onClick = {}) { Text("Log in with AniList") }
            }
        } else {
            LoginCardR2(1, ui, "Log in with AniList", "Sync your Library, scores and favourites.", null)
        }
    }
}

@Composable
private fun LapsedUses(ui: Ui, option: Int) {
    val c = ui.catalogue
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Gallery(ui) {
            GalleryItem("Home · lapsed") {
                Column(Modifier.padding(bottom = 12.dp)) {
                    ShelfTopBar("Home", ui, bell = true)
                    LapsedBanner(option)
                    Spacer(Modifier.height(8.dp))
                    Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        c.continueEntries.take(2).forEach { ShelfEntryItem(it, ui, showStatus = false) }
                    }
                }
            }
            GalleryItem("Library · lapsed, with Pending edits") {
                Column(Modifier.padding(bottom = 12.dp)) {
                    Row(Modifier.padding(16.dp)) { Text("Anime | Manga  ·  Watching 12", style = MaterialTheme.typography.titleSmall) }
                    LapsedBanner(option)
                    Text("3 changes waiting to sync", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp, 6.dp))
                    Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        c.continueEntries.drop(2).take(2).forEach { ShelfEntryItem(it, ui, showStatus = false) }
                    }
                }
            }
            GalleryItem("An online-only action while lapsed (the heart, Edit order)") {
                Column(Modifier.padding(16.dp)) {
                    SnackbarR2("Log in again to save this", "Log in")
                }
            }
        }
        Spacer(Modifier.height(96.dp))
    }
}

/** A Material snackbar, drawn in place for the gallery. */
@Composable
fun SnackbarR2(text: String, action: String?) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.extraSmall, color = cs.inverseSurface, shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp).height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, style = MaterialTheme.typography.bodyMedium, color = cs.inverseOnSurface, modifier = Modifier.weight(1f))
            if (action != null) TextButton(onClick = {}) { Text(action, color = cs.inversePrimary) }
        }
    }
}

@Composable
private fun LoginPageFrame(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {}) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Text("Log in", style = MaterialTheme.typography.titleLarge)
        }
        Box(Modifier.fillMaxWidth().height(320.dp).padding(24.dp), contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun LoginAndroid(ui: Ui) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Gallery(ui) {
            GalleryItem("1 · Behind the Custom Tab") {
                LoginPageFrame {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        CircularProgressIndicator()
                        Text("Waiting for AniList…", style = MaterialTheme.typography.titleMedium)
                        Text("Log in on AniList's page, then come back here.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
                        OutlinedButton(onClick = {}) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(18.dp))
                            Text("Open AniList again", Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
            GalleryItem("2 · The redirect came back") {
                LoginPageFrame {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        CircularProgressIndicator()
                        Text("Logging in…", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            GalleryItem("3 · Cancelled on AniList's page") {
                LoginPageFrame { LoginError(Icons.Rounded.ErrorOutline, "You didn't log in", "AniList's page closed before you approved AniKanso.") }
            }
            GalleryItem("3 · Offline") {
                LoginPageFrame { LoginError(Icons.Rounded.CloudOff, "You're offline", "Connect to the internet to log in.") }
            }
            GalleryItem("3 · AniList refused the token") {
                LoginPageFrame { LoginError(Icons.Rounded.ErrorOutline, "AniList didn't accept the login", "Try again; if it keeps happening, AniList may be having trouble.") }
            }
        }
        Spacer(Modifier.height(96.dp))
    }
}

@Composable
private fun LoginError(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String) {
    val cs = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, Modifier.size(40.dp), tint = cs.error)
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
        Button(onClick = {}) { Text("Try again") }
    }
}

@Composable
private fun LoginDesktop(ui: Ui) {
    val errors = listOf(null, "That isn't an AniList token", "AniList didn't accept this token, get a new one", "You're offline")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Gallery(ui, itemWidth = 420.dp) {
            errors.forEachIndexed { i, error ->
                GalleryItem(if (error == null) "Desktop LoginKey · two steps" else "Error ${i}: $error", width = 420.dp) {
                    DesktopLoginPage(error, filled = error != null)
                }
            }
        }
        Spacer(Modifier.height(96.dp))
    }
}

@Composable
private fun DesktopLoginPage(error: String?, filled: Boolean) {
    val cs = MaterialTheme.colorScheme
    var token by remember { mutableStateOf(if (filled) "eyJ0eXAiOiJKV1QiLCJhbGciOi…" else "") }
    var shown by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {}) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Text("Log in with AniList", style = MaterialTheme.typography.titleLarge)
        }
        Column(Modifier.padding(horizontal = 16.dp).widthIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Step(1, "Open AniList and approve AniKanso") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {}) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(18.dp))
                        Text("Open AniList", Modifier.padding(start = 8.dp))
                    }
                    TextButton(onClick = {}) {
                        Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp))
                        Text("Copy link", Modifier.padding(start = 8.dp))
                    }
                }
            }
            Step(2, "Paste the token AniList shows") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = token, onValueChange = { token = it },
                        label = { Text("Token") },
                        singleLine = true,
                        isError = error != null,
                        supportingText = error?.let { { Text(it) } },
                        leadingIcon = { Icon(Icons.Rounded.Lock, null) },
                        trailingIcon = {
                            IconButton(onClick = { shown = !shown }) { Icon(if (shown) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, if (shown) "Hide" else "Show") }
                        },
                        visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth().protoTextField(),
                    )
                    Button(onClick = {}, enabled = token.isNotBlank()) { Text("Log in") }
                }
            }
        }
    }
}

@Composable
private fun Step(n: Int, title: String, content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp)) {
            Box(Modifier.size(28.dp).clip(CircleShape).background(cs.primary), contentAlignment = Alignment.Center) {
                Text("$n", style = MaterialTheme.typography.labelLarge, color = cs.onPrimary)
            }
            Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 3.dp))
                content()
            }
        }
    }
}

@Composable
private fun DifferentUser(ui: Ui) {
    Box(Modifier.fillMaxSize()) {
        WithNavigation(Variant.F, ui, Screen.Home) { ShelfScreens.Home(ui) }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f)), contentAlignment = Alignment.Center) {
            AlertDialogR2(
                title = "Log in as yuki_watches?",
                body = "kanso_reader has 3 changes that haven't synced. Logging in as yuki_watches deletes them.",
                confirm = "Log in as yuki_watches",
                dismiss = "Cancel",
            )
        }
    }
}

/** A Material basic dialog, drawn in place (Navigation 3's DialogSceneStrategy draws the real one). */
@Composable
fun AlertDialogR2(title: String, body: String, confirm: String, dismiss: String, extra: String? = null) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.extraLarge, color = cs.surfaceContainerHigh, modifier = Modifier.widthIn(max = 360.dp).padding(24.dp)) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = {}) { Text(dismiss) }
                if (extra != null) TextButton(onClick = {}) { Text(extra) }
                TextButton(onClick = {}) { Text(confirm) }
            }
        }
    }
}
