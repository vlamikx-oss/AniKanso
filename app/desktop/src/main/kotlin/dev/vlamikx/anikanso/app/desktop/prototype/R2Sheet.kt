// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 24, round two). Throwaway. The edit-entry sheet over Library (Edit-entry sheet and entry
// rules, ticket 21): no footer, every change applies as made; at most 640 dp wide. Edits here stay in memory.

package dev.vlamikx.anikanso.app.desktop.prototype

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.SentimentNeutral
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
fun SheetScreen(ui: Ui, option: Int, part: Int) {
    if (part == 5) return ScoreControlsGallery(ui)
    val type = if (Proto.mangaInSheet) MediaType.Manga else MediaType.Anime
    val entry = remember(ui.catalogue, type) {
        ui.catalogue.library.firstOrNull { it.media.type == type && it.status == EntryStatus.Current && it.score != null && it.customLists.isNotEmpty() }
            ?: ui.catalogue.library.first { it.media.type == type && it.status == EntryStatus.Current }
    }
    val notInLibrary = remember(ui.catalogue, type) {
        (if (type == MediaType.Anime) ui.catalogue.anime else ui.catalogue.manga).first { ui.catalogue.entry(it.id) == null }
    }
    Box(Modifier.fillMaxSize()) {
        WithNavigation(Variant.F, ui, Screen.Library) { ShelfScreens.Library(ui) }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f)))
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = 640.dp).fillMaxWidth().fillMaxHeight(0.9f),
        ) {
            Column {
                Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(32.dp, 4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)))
                }
                when (part) {
                    1 -> { SheetHeader(notInLibrary); AddToLibrary(notInLibrary) }
                    2 -> SheetLoading()
                    3 -> SheetFailed()
                    4 -> LoginCardR2(Proto.optionOf(Screen.Login), ui, "Log in to track this", "Keep your progress, scores and notes on AniList.", null)
                    else -> if (Proto.iconFirst) IconFirstSheetFields(ui, entry, option) else SheetFields(ui, entry, option)
                }
            }
        }
    }
}

@Composable
internal fun SheetHeader(m: Media) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Cover(m.coverMedium, m.color, MaterialTheme.shapes.small, Modifier.size(48.dp, 68.dp))
        Column(Modifier.padding(start = 16.dp)) {
            Text(m.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(formatLabel(m.format), m.lengthText()).joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        }
    }
}

private val StatusIcons: Map<EntryStatus, ImageVector> = mapOf(
    EntryStatus.Current to Icons.Rounded.PlayArrow,
    EntryStatus.Repeating to Icons.Rounded.Replay,
    EntryStatus.Planning to Icons.Rounded.Bookmark,
    EntryStatus.Completed to Icons.Rounded.CheckCircle,
    EntryStatus.Paused to Icons.Rounded.Pause,
    EntryStatus.Dropped to Icons.Rounded.Stop,
)

@Composable
private fun AddToLibrary(m: Media) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Add to your Library", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 3) {
            EntryStatus.entries.forEach { st ->
                Surface(onClick = {}, shape = MaterialTheme.shapes.medium, color = cs.surfaceContainerHigh, modifier = Modifier.weight(1f)) {
                    Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(StatusIcons.getValue(st), null, tint = cs.primary)
                        Text(st.label(m.type), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetLoading() {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp, 68.dp).clip(MaterialTheme.shapes.small).background(cs.surfaceContainerHighest))
            Column(Modifier.padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(180.dp, 16.dp).clip(CircleShape).background(cs.surfaceContainerHighest))
                Box(Modifier.size(110.dp, 12.dp).clip(CircleShape).background(cs.surfaceContainerHighest))
            }
        }
        repeat(4) { Box(Modifier.fillMaxWidth().height(48.dp).clip(MaterialTheme.shapes.medium).background(cs.surfaceContainerHighest)) }
    }
}

@Composable
private fun SheetFailed() {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Couldn't load this title", style = MaterialTheme.typography.titleMedium)
        Text("You're offline", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        Button(onClick = {}) { Text("Retry") }
    }
}

@Composable
private fun SheetFields(ui: Ui, entry: Entry, option: Int) {
    val cs = MaterialTheme.colorScheme
    val m = entry.media
    var status by remember(entry) { mutableStateOf(entry.status) }
    var progress by remember(entry) { mutableIntStateOf(entry.progress) }
    var volumes by remember(entry) { mutableIntStateOf(m.volumes?.let { it / 2 } ?: 4) }
    var raw by remember(entry) { mutableIntStateOf(((entry.score ?: 0.0) * 10).roundToInt()) }
    var notes by remember(entry) { mutableStateOf("Rewatching the second cour with friends on Fridays.") }
    var lists by remember(entry) { mutableStateOf(entry.customLists.toSet()) }
    var hidden by remember(entry) { mutableStateOf(false) }
    var private by remember(entry) { mutableStateOf(false) }
    var repeats by remember(entry) { mutableIntStateOf(1) }
    val allLists = ui.catalogue.library.filter { it.media.type == m.type }.flatMap { it.customLists }.distinct()
    Column(Modifier.verticalScroll(rememberScrollState())) {
        SheetHeader(m)
        HorizontalDivider(color = cs.outlineVariant)
        Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            // 1. Status.
            StatusPicker(ui, option, status, m.type) { status = it }
            // 2. Progress.
            val unit = if (m.type == MediaType.Anime) "Episodes" else "Chapters"
            Stepper(unit, progress, m.total) { progress = it.coerceIn(0, m.total ?: Int.MAX_VALUE) }
            if (m.type == MediaType.Manga) Stepper("Volumes", volumes, m.volumes) { volumes = it.coerceIn(0, m.volumes ?: Int.MAX_VALUE) }
            // 3. Score, then advanced scores.
            FieldLabel("Score")
            ScoreControl(Proto.scoreFormat, raw) { raw = it }
            if (Proto.advanced && Proto.scoreFormat in setOf(ScoreFormat.Point100, ScoreFormat.Point10Decimal)) AdvancedScores(raw) { raw = it }
            // 4. Dates.
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DateField("Started", "March 2019", Modifier.weight(1f))
                DateField("Completed", null, Modifier.weight(1f))
            }
            // 5. Rewatches.
            Stepper((if (m.type == MediaType.Anime) "Rewatched " else "Reread ") + (if (repeats == 1) "once" else "$repeats times"), repeats, null, showValue = false) { repeats = it.coerceAtLeast(0) }
            // 6. Notes.
            OutlinedTextField(
                value = notes, onValueChange = { notes = it.take(6000) },
                label = { Text("Notes") },
                minLines = 2,
                supportingText = if (notes.length >= 5500) { { Text("${notes.length} / 6,000") } } else null,
                modifier = Modifier.fillMaxWidth().protoTextField(),
            )
            // 7. Custom lists, then Hide.
            if (allLists.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FieldLabel("Custom lists")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        allLists.forEach { name ->
                            FilterChip(selected = name in lists, onClick = { lists = if (name in lists) lists - name else lists + name }, label = { Text(name) })
                        }
                    }
                    SwitchRow("Hide from status lists", if (hidden && lists.isEmpty()) "Shows only in search" else null, hidden) { hidden = it }
                }
            }
            // 8. Private.
            SwitchRow("Private", "Only you can see this entry", private) { private = it }
            // 9. Remove.
            TextButton(onClick = {}, colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = cs.error)) {
                Icon(Icons.Rounded.DeleteOutline, null)
                Text("Remove from Library", Modifier.padding(start = 8.dp))
            }
            Text(
                "No Save: each change applies as made (written to Room, merged into the Pending edit). Closes by swipe, back, Escape or a tap outside.",
                style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun StatusPicker(ui: Ui, option: Int, status: EntryStatus, type: MediaType, onPick: (EntryStatus) -> Unit) {
    val cs = MaterialTheme.colorScheme
    when (option) {
        0 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FieldLabel("Status")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(0.dp), maxItemsInEachRow = if (ui.wide) 3 else 2) {
                EntryStatus.entries.forEach { st ->
                    FilterChip(
                        selected = st == status, onClick = { onPick(st) },
                        label = { Text(st.label(type), maxLines = 1) },
                        leadingIcon = { Icon(StatusIcons.getValue(st), null, Modifier.size(18.dp)) },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.secondaryContainer),
                    )
                }
            }
        }
        1 -> {
            var open by remember { mutableStateOf(false) }
            Box {
                Surface(onClick = { open = true }, shape = MaterialTheme.shapes.medium, color = cs.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(StatusIcons.getValue(status), null, tint = cs.onSecondaryContainer)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text("Status", style = MaterialTheme.typography.labelSmall, color = cs.onSecondaryContainer.copy(alpha = 0.7f))
                            Text(status.label(type), style = MaterialTheme.typography.titleMedium, color = cs.onSecondaryContainer)
                        }
                        Icon(Icons.Rounded.KeyboardArrowDown, null, tint = cs.onSecondaryContainer)
                    }
                }
                DropdownMenu(open, onDismissRequest = { open = false }) {
                    EntryStatus.entries.forEach { st ->
                        DropdownMenuItem(text = { Text(st.label(type)) }, leadingIcon = { Icon(StatusIcons.getValue(st), null) }, onClick = { onPick(st); open = false })
                    }
                }
            }
        }
        else -> Column {
            FieldLabel("Status")
            EntryStatus.entries.forEach { st ->
                Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { onPick(st) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = st == status, onClick = { onPick(st) })
                    Icon(StatusIcons.getValue(st), null, Modifier.size(20.dp), tint = if (st == status) cs.primary else cs.onSurfaceVariant)
                    Text(st.label(type), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
                }
            }
        }
    }
}

@Composable
private fun Stepper(label: String, value: Int, total: Int?, showValue: Boolean = true, onChange: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            if (showValue) {
                FieldLabel(label)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$value", style = MaterialTheme.typography.headlineSmall)
                    total?.let { Text(" / $it", style = MaterialTheme.typography.titleMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(bottom = 2.dp)) }
                }
            } else {
                Text(label, style = MaterialTheme.typography.bodyLarge)
            }
        }
        FilledTonalIconButton(onClick = { onChange(value - 1) }, enabled = value > 0) { Icon(Icons.Rounded.Remove, "Less") }
        Spacer(Modifier.width(8.dp))
        FilledTonalIconButton(onClick = { onChange(value + 1) }, enabled = total == null || value < total) { Icon(Icons.Rounded.Add, "More") }
    }
}

@Composable
internal fun DateField(label: String, value: String?, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    Surface(onClick = {}, shape = MaterialTheme.shapes.small, color = Color.Transparent, modifier = modifier.border(1.dp, cs.outline, MaterialTheme.shapes.small)) {
        Row(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Event, null, Modifier.size(20.dp), tint = cs.onSurfaceVariant)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                Text(value ?: "Not set", style = MaterialTheme.typography.bodyLarge, color = if (value == null) cs.onSurfaceVariant else cs.onSurface)
            }
            if (value != null) IconButton(onClick = {}, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.Close, "Clear $label", Modifier.size(18.dp)) }
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!on) }, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Switch(checked = on, onCheckedChange = onChange)
    }
}

// --- Score controls, one per Score format. Tapping the selected value clears it. -------------------------------------

@Composable
fun ScoreControl(format: ScoreFormat, raw: Int, compact: Boolean = false, onRaw: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    when (format) {
        ScoreFormat.Point100 -> Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (raw == 0) "—" else "$raw", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.width(56.dp))
                Slider(value = raw.toFloat(), onValueChange = { onRaw(it.roundToInt()) }, valueRange = 0f..100f, modifier = Modifier.weight(1f))
                TextButton(onClick = { onRaw(0) }, enabled = raw > 0) { Text("Clear") }
            }
            if (!compact) Text("A whole number, 0–100; drag or type it", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
        }
        ScoreFormat.Point10Decimal -> Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(onClick = { onRaw((raw - 5).coerceAtLeast(0)) }, enabled = raw > 0) { Icon(Icons.Rounded.Remove, "Less") }
            OutlinedTextField(
                value = if (raw == 0) "" else scoreIn(raw, format), onValueChange = { s -> s.toDoubleOrNull()?.let { onRaw((it * 10).roundToInt().coerceIn(0, 100)) } ?: run { if (s.isEmpty()) onRaw(0) } },
                placeholder = { Text("—") }, singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center),
                modifier = Modifier.width(96.dp).padding(horizontal = 8.dp).protoTextField(),
            )
            FilledTonalIconButton(onClick = { onRaw((raw + 5).coerceAtMost(100)) }, enabled = raw < 100) { Icon(Icons.Rounded.Add, "More") }
            if (!compact) Text("/ 10 · − and + by 0.5, tenths typed", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp)) else Text("/ 10", style = MaterialTheme.typography.titleMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
        }
        ScoreFormat.Point10 -> {
            val value = raw / 10
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (1..10).forEach { n ->
                    val selected = value == n
                    Surface(
                        onClick = { onRaw(if (selected) 0 else n * 10) },
                        shape = MaterialTheme.shapes.small,
                        color = if (selected) cs.primary else if (n <= value) cs.primaryContainer else cs.surfaceContainerHighest,
                        modifier = Modifier.weight(1f).height(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("$n", style = MaterialTheme.typography.labelLarge, color = if (selected) cs.onPrimary else cs.onSurface)
                        }
                    }
                }
            }
        }
        ScoreFormat.Point5 -> {
            val value = if (raw == 0) 0 else stars(raw)
            Row(verticalAlignment = Alignment.CenterVertically) {
                (1..5).forEach { n ->
                    Icon(
                        if (n <= value) Icons.Rounded.Star else Icons.Rounded.StarOutline, "$n stars",
                        tint = if (n <= value) cs.primary else cs.onSurfaceVariant,
                        modifier = Modifier.size(44.dp).clip(CircleShape).clickable { onRaw(if (value == n) 0 else listOf(10, 30, 50, 70, 90)[n - 1]) }.padding(4.dp),
                    )
                }
                if (!compact) Text(if (value == 0) "No score" else "$value of 5", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
            }
        }
        ScoreFormat.Point3 -> {
            val value = if (raw == 0) -1 else listOf(36, 61, 101).indexOfFirst { raw < it }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(
                    Icons.Rounded.SentimentDissatisfied to "Disliked",
                    Icons.Rounded.SentimentNeutral to "Average",
                    Icons.Rounded.SentimentSatisfied to "Liked",
                ).forEachIndexed { i, (face, label) ->
                    val selected = value == i
                    Hint(label) { Surface(
                        onClick = { onRaw(if (selected) 0 else listOf(35, 60, 85)[i]) },
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) cs.primaryContainer else cs.surfaceContainerHighest,
                        modifier = Modifier.width(if (compact) 64.dp else 88.dp),
                    ) {
                        Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(face, null, Modifier.size(32.dp), tint = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant)
                            if (!compact) Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant)
                        }
                    } }
                }
            }
        }
    }
}

@Composable
internal fun AdvancedScores(raw: Int, onMean: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val names = listOf("Story", "Characters", "Visuals", "Audio", "Enjoyment")
    var values by remember { mutableStateOf(listOf(85, 90, 70, 0, 95)) }
    Surface(shape = MaterialTheme.shapes.medium, color = cs.surfaceContainer) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Advanced scores · the score becomes their mean", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            names.forEachIndexed { i, name ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(96.dp))
                    Slider(
                        value = values[i].toFloat(),
                        onValueChange = { v ->
                            values = values.toMutableList().also { it[i] = v.roundToInt() }
                            val nonZero = values.filter { it > 0 }
                            if (nonZero.isNotEmpty()) onMean(nonZero.average().toInt())
                        },
                        valueRange = 0f..100f, modifier = Modifier.weight(1f),
                    )
                    Text(if (values[i] == 0) "—" else scoreIn(values[i], Proto.scoreFormat), style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(40.dp), textAlign = TextAlign.End)
                }
            }
        }
    }
}

@Composable
private fun ScoreControlsGallery(ui: Ui) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Gallery(ui, itemWidth = 460.dp) {
            ScoreFormat.entries.forEach { f ->
                var raw by remember(f) { mutableIntStateOf(if (f == ScoreFormat.Point3) 60 else 75) }
                GalleryItem("${f.label} · shown \"${if (raw == 0) "no score" else scoreIn(raw, f)}\", raw $raw", width = 460.dp) {
                    Box(Modifier.padding(16.dp)) { ScoreControl(f, raw) { raw = it } }
                }
            }
        }
        Spacer(Modifier.height(96.dp))
    }
}
