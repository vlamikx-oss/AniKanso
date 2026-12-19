// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 24, Design language, round two). Throwaway code on `prototype/13-design-language`.
//
// Round two draws the pieces round one left out, all in Shelf (ADR-0074). The language is settled, so the floating bar
// on these screens switches the open *structural* choices of the piece on screen (Option 1, 2, 3), not languages. The
// strip's third row picks the part of the screen and its own controls (score format, entry state, …).

package dev.vlamikx.anikanso.app.desktop.prototype

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A structural option of a round-two screen: what the floating bar switches. */
data class Option(val label: String, val pitch: String)

/** A round-two screen: its parts (the strip's third row) and its options (the floating bar). */
class RoundTwoScreen(val parts: List<String>, private val options: List<Option>, private val iconOptions: List<Option>? = null) {
    /** The options on show: the icon-first ones while the strip's "Icon-first" is on, where the screen has them. */
    val current: List<Option> get() = if (Proto.iconFirst && iconOptions != null) iconOptions else options
}

val RoundTwoScreens: Map<Screen, RoundTwoScreen> = mapOf(
    Screen.Profile to RoundTwoScreen(
        parts = listOf("Profile", "Stats", "Favourites", "Edit order"),
        options = listOf(
            Option("Banner hero", "The banner across the top, the avatar over its edge (Media details' hero); stats cards stacked; favourites titled under the cover"),
            Option("Header card", "The banner inside a tonal card with the avatar and name on it; stats cards side by side; favourites titled on the cover"),
            Option("Tonal row", "No banner: a tonal surface with the avatar beside the name; stats as one card with two halves; favourites titled under the cover"),
        ),
    ),
    Screen.Sheet to RoundTwoScreen(
        parts = listOf("In Library", "Not in Library", "Loading", "Couldn't load", "Guest", "Score controls"),
        options = listOf(
            Option("Status chips", "The six statuses as a 3 × 2 grid of selectable chips"),
            Option("Status menu", "One status field that opens a menu, like Media details' status button"),
            Option("Status list", "The six statuses as a radio list, each with its icon"),
        ),
        iconOptions = listOf(
            Option("Paired rows", "Icon-first: the status icon row, then short fields two to a row (progress and rewatches, the dates, hide and private)"),
            Option("One field per row", "Icon-first: the status icon row, then each field its own row: icon, value, controls"),
        ),
    ),
    Screen.Login to RoundTwoScreen(
        parts = listOf("Login card uses", "Lapsed banner", "LoginKey · Android", "LoginKey · desktop", "Different user"),
        options = listOf(
            Option("Plain", "The login card as centred text and buttons on the background"),
            Option("Tonal card", "The login card in a tonal card with an icon; the lapsed banner a tonal card"),
            Option("Cover collage", "The login card over a fan of trending covers; the lapsed banner a thin strip"),
        ),
    ),
    Screen.States to RoundTwoScreen(
        parts = listOf("Failed load", "429 countdown", "Snackbars", "Placeholders", "Empty states"),
        options = listOf(
            Option("Centred", "Icon, words and the action centred in the space the content would take"),
            Option("In a card", "The same words in a tonal card where the first item would be"),
        ),
    ),
    Screen.Search to RoundTwoScreen(
        parts = listOf("Library search", "Discover search", "People results", "Genre and tag picker", "Seasonal bar"),
        options = listOf(
            Option("Field in the bar", "The field takes the top bar's place; chips with the value and a ▾"),
            Option("Search bar", "A pill search bar under the top bar; chips label over value"),
        ),
    ),
    Screen.Credits to RoundTwoScreen(
        parts = listOf("See all · characters", "See all · staff", "Character", "Staff", "Studio"),
        options = listOf(
            Option("Portrait beside", "The portrait at the left with name, native name and the heart beside it"),
            Option("Centred portrait", "A large centred portrait over a tonal band, the name under it"),
        ),
    ),
    Screen.Inbox to RoundTwoScreen(
        parts = listOf("Inbox", "Inbox · Guest", "Settings · notifications off"),
        options = listOf(
            Option("List rows", "Full-width rows with dividers; unseen ones tinted, with a dot"),
            Option("Cards", "Each item a tonal card; unseen ones in a brighter container"),
        ),
    ),
)

enum class ScoreFormat(val label: String) {
    Point100("100"), Point10Decimal("10.0"), Point10("10"), Point5("Stars"), Point3("Smileys");
}

/** The round-two prototype state the strip, the floating bar and the screens share. */
object Proto {
    val option = mutableStateMapOf<Screen, Int>()
    val part = mutableStateMapOf<Screen, Int>()
    var scoreFormat by mutableStateOf(ScoreFormat.Point10Decimal)
    var advanced by mutableStateOf(false)
    var mangaInSheet by mutableStateOf(false)
    var lapsed by mutableStateOf(false)
    var textFocused by mutableStateOf(false)
    var toast by mutableIntStateOf(0)

    /** The owner's direction (2026-12-19): icon-first, always with hints. Off shows round two as first drawn. */
    var iconFirst by mutableStateOf(true)

    fun optionOf(screen: Screen): Int = (option[screen] ?: 0).coerceAtMost((RoundTwoScreens[screen]?.current?.size ?: 1) - 1)
    fun partOf(screen: Screen): Int = part[screen] ?: 0

    fun cycle(screen: Screen, delta: Int) {
        val n = RoundTwoScreens[screen]?.current?.size ?: return
        option[screen] = (optionOf(screen).coerceAtMost(n - 1) + delta + n) % n
    }
}

/** Marks a text field, so ← and → edit text instead of switching options. */
fun Modifier.protoTextField(): Modifier = onFocusChanged { Proto.textFocused = it.isFocused }

@Composable
fun RoundTwoContent(screen: Screen, ui: Ui) {
    val option = Proto.optionOf(screen)
    when (screen) {
        Screen.Profile -> ProfileScreens(ui, option, Proto.partOf(screen))
        Screen.Sheet -> SheetScreen(ui, option, Proto.partOf(screen))
        Screen.Login -> LoginScreens(ui, option, Proto.partOf(screen))
        Screen.States -> StatesScreen(ui, option, Proto.partOf(screen))
        Screen.Search -> SearchScreens(ui, option, Proto.partOf(screen))
        Screen.Credits -> CreditsScreens(ui, option, Proto.partOf(screen))
        Screen.Inbox -> InboxScreens(ui, option, Proto.partOf(screen))
        else -> Unit
    }
}

/** The strip's third row on a round-two screen. */
@Composable
fun RoundTwoStrip(screen: Screen) {
    val r2 = RoundTwoScreens[screen]
    if (r2 == null) {
        if (screen in setOf(Screen.Home, Screen.Library, Screen.Discover, Screen.Details)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StripLabel("ROUND TWO")
                StripToggle("Icon-first", Proto.iconFirst) { Proto.iconFirst = !Proto.iconFirst }
                StripLabel("score format")
                ScoreFormat.entries.forEach { f -> StripToggle(f.label, Proto.scoreFormat == f) { Proto.scoreFormat = f } }
            }
        }
        return
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
        StripLabel("ROUND TWO")
        StripToggle("Icon-first", Proto.iconFirst) { Proto.iconFirst = !Proto.iconFirst }
        StripLabel("part")
        r2.parts.forEachIndexed { i, p -> StripToggle(p, Proto.partOf(screen) == i) { Proto.part[screen] = i } }
        if (screen == Screen.Sheet || screen == Screen.Profile) {
            StripLabel("score format")
            ScoreFormat.entries.forEach { f -> StripToggle(f.label, Proto.scoreFormat == f) { Proto.scoreFormat = f } }
        }
        if (screen == Screen.Sheet) {
            StripToggle("Advanced scores", Proto.advanced) { Proto.advanced = !Proto.advanced }
            StripToggle("Manga", Proto.mangaInSheet) { Proto.mangaInSheet = !Proto.mangaInSheet }
        }
        if (screen == Screen.Profile) {
            StripToggle("Lapsed", Proto.lapsed) { Proto.lapsed = !Proto.lapsed }
        }
    }
}

// --- Gallery: several states of one piece side by side, each in a labelled frame -----------------------------------

@Composable
fun GalleryItem(label: String, width: Dp = 380.dp, content: @Composable () -> Unit) {
    Column(Modifier.width(width).padding(bottom = 20.dp)) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
        Box(
            Modifier.fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.background, RoundedCornerShape(16.dp)),
        ) { content() }
    }
}

@Composable
fun GalleryNote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

val PrototypeNoteColor = Color(0xFF9A9AA0)

/** Arranges gallery items in as many columns as fit. */
@Composable
fun Gallery(ui: Ui, itemWidth: Dp = 380.dp, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
    ) { content() }
}

// --- Scores in the Viewer's format ----------------------------------------------------------------------------------

/** The raw 0–100 score, read through AniList's buckets into [format] (Edit-entry sheet and entry rules). */
fun scoreIn(raw: Int, format: ScoreFormat): String = when (format) {
    ScoreFormat.Point100 -> "$raw"
    ScoreFormat.Point10Decimal -> if (raw % 10 == 0) "${raw / 10}" else "${raw / 10}.${raw % 10}"
    ScoreFormat.Point10 -> "${raw / 10}"
    ScoreFormat.Point5 -> "${stars(raw)}"
    ScoreFormat.Point3 -> smiley(raw)
}

fun stars(raw: Int): Int = when {
    raw < 30 -> 1
    raw < 50 -> 2
    raw < 70 -> 3
    raw < 90 -> 4
    else -> 5
}

fun smiley(raw: Int): String = when {
    raw < 36 -> "🙁"
    raw < 61 -> "😐"
    else -> "🙂"
}

/** A mean score (0–100) in the Viewer's format. */
fun meanIn(mean: Double, format: ScoreFormat): String = when (format) {
    ScoreFormat.Point100 -> "${mean.toInt()}"
    ScoreFormat.Point10Decimal -> String.format("%.1f", mean / 10)
    ScoreFormat.Point5 -> "${stars(mean.toInt())}★"
    else -> scoreIn(mean.toInt(), format)
}
