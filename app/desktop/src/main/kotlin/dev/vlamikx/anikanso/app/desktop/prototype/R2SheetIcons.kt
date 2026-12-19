// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 24, round two, owner's direction 2026-12-19). Throwaway. The edit-entry sheet,
// icon-first: one row of six status icons (the picked one shows its word), then each field as a leading icon with a
// tooltip, its value and its controls, no text labels; empty values show placeholders. Option 1 pairs the short
// fields two to a row; option 2 gives each field its own row.

package dev.vlamikx.anikanso.app.desktop.prototype

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun IconFirstSheetFields(ui: Ui, entry: Entry, option: Int) {
    val cs = MaterialTheme.colorScheme
    val m = entry.media
    val anime = m.type == MediaType.Anime
    val paired = option == 0
    var status by remember(entry) { mutableStateOf(entry.status) }
    var progress by remember(entry) { mutableIntStateOf(entry.progress) }
    var volumes by remember(entry) { mutableIntStateOf(m.volumes?.let { it / 2 } ?: 4) }
    var raw by remember(entry) { mutableIntStateOf(((entry.score ?: 0.0) * 10).roundToInt()) }
    var notes by remember(entry) { mutableStateOf("") }
    var lists by remember(entry) { mutableStateOf(entry.customLists.toSet()) }
    var hidden by remember(entry) { mutableStateOf(false) }
    var private by remember(entry) { mutableStateOf(false) }
    var repeats by remember(entry) { mutableIntStateOf(1) }
    var started by remember(entry) { mutableStateOf<String?>("March 2019") }
    var completed by remember(entry) { mutableStateOf<String?>(null) }
    val allLists = ui.catalogue.library.filter { it.media.type == m.type }.flatMap { it.customLists }.distinct()
    val unit = if (anime) "episode" else "chapter"

    val progressField: @Composable (Modifier) -> Unit = { mod ->
        CountField(mod, AppIcons.progress(m.type), if (anime) "Episodes watched" else "Chapters read", progress, m.total, "One fewer $unit", "One more $unit") {
            progress = it.coerceIn(0, m.total ?: Int.MAX_VALUE)
        }
    }
    val volumesField: @Composable (Modifier) -> Unit = { mod ->
        CountField(mod, AppIcons.Volumes, "Volumes read", volumes, m.volumes, "One fewer volume", "One more volume") { volumes = it.coerceIn(0, m.volumes ?: Int.MAX_VALUE) }
    }
    val repeatsField: @Composable (Modifier) -> Unit = { mod ->
        CountField(mod, AppIcons.Rewatches, if (anime) "Times rewatched" else "Times reread", repeats, null, "One fewer", "One more") { repeats = it.coerceAtLeast(0) }
    }
    val startedField: @Composable (Modifier) -> Unit = { mod -> IconDate(mod, AppIcons.Started, "Started", started, "Not started") { started = null } }
    val completedField: @Composable (Modifier) -> Unit = { mod -> IconDate(mod, AppIcons.Completed, "Completed", completed, "Not completed") { completed = null } }

    Column(Modifier.verticalScroll(rememberScrollState())) {
        SheetHeader(m)
        HorizontalDivider(color = cs.outlineVariant)
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(if (paired) 14.dp else 10.dp)) {
            StatusIconRow(status, m.type) { status = it }
            if (paired) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    progressField(Modifier.weight(1f))
                    if (anime) repeatsField(Modifier.weight(1f)) else volumesField(Modifier.weight(1f))
                }
                if (!anime) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { repeatsField(Modifier.weight(1f)); Spacer(Modifier.weight(1f)) }
            } else {
                progressField(Modifier.fillMaxWidth())
                if (!anime) volumesField(Modifier.fillMaxWidth())
            }
            IconRow(AppIcons.Score.of(raw > 0), "Score (${Proto.scoreFormat.label})") {
                Box(Modifier.weight(1f)) { ScoreControl(Proto.scoreFormat, raw, compact = true) { raw = it } }
            }
            if (Proto.advanced && Proto.scoreFormat in setOf(ScoreFormat.Point100, ScoreFormat.Point10Decimal)) AdvancedScores(raw) { raw = it }
            if (paired) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { startedField(Modifier.weight(1f)); completedField(Modifier.weight(1f)) }
            } else {
                startedField(Modifier.fillMaxWidth())
                completedField(Modifier.fillMaxWidth())
                repeatsField(Modifier.fillMaxWidth())
            }
            IconRow(AppIcons.Notes.of(notes.isNotEmpty()), "Notes", top = true) {
                OutlinedTextField(
                    value = notes, onValueChange = { notes = it.take(6000) },
                    placeholder = { Text("Add notes") },
                    minLines = 1,
                    supportingText = if (notes.length >= 5500) { { Text("${notes.length} / 6,000") } } else null,
                    modifier = Modifier.weight(1f).protoTextField(),
                )
            }
            if (allLists.isNotEmpty()) {
                IconRow(AppIcons.CustomLists.of(lists.isNotEmpty()), "Custom lists") {
                    FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        allLists.forEach { name -> FilterChip(selected = name in lists, onClick = { lists = if (name in lists) lists - name else lists + name }, label = { Text(name) }) }
                    }
                }
            }
            val hideHint = if (hidden && lists.isEmpty()) "Hidden from status lists: shows only in search" else "Hide from status lists"
            if (paired) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (allLists.isNotEmpty() || hidden) IconToggleChip(AppIcons.Hidden, "Hide", hideHint, hidden) { hidden = it }
                    IconToggleChip(AppIcons.Private, "Private", "Private: only you can see this entry", private) { private = it }
                    Spacer(Modifier.weight(1f))
                    RemoveButton()
                }
                if (hidden && lists.isEmpty()) Text("Shows only in search", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            } else {
                if (allLists.isNotEmpty() || hidden) IconSwitchRow(AppIcons.Hidden, "Hide from status lists", if (hidden && lists.isEmpty()) "Shows only in search" else null, hidden) { hidden = it }
                IconSwitchRow(AppIcons.Private, "Private", "Only you can see this entry", private) { private = it }
                RemoveButton()
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** Six status icons in one row; the picked one widens to show its word. Each has a tooltip. */
@Composable
fun StatusIconRow(status: EntryStatus, type: MediaType, onPick: (EntryStatus) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        EntryStatus.entries.forEach { st ->
            val label = st.label(type)
            if (st == status) {
                Hint(label) {
                    FilledTonalButton(onClick = {}, contentPadding = PaddingValues(horizontal = 14.dp), colors = ButtonDefaults.filledTonalButtonColors(containerColor = cs.secondaryContainer)) {
                        Icon(AppIcons.status(st).on, null, Modifier.size(20.dp))
                        Text(label, modifier = Modifier.padding(start = 8.dp), maxLines = 1)
                    }
                }
            } else {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Hint(label) { IconButton(onClick = { onPick(st) }) { Icon(AppIcons.status(st).off, label, tint = cs.onSurfaceVariant) } }
                }
            }
        }
    }
}

/** A field row: the leading icon (its tooltip is the field's name), then the content. */
@Composable
private fun IconRow(icon: ImageVector, hint: String, top: Boolean = false, content: @Composable RowScope.() -> Unit) {
    Row(verticalAlignment = if (top) Alignment.Top else Alignment.CenterVertically) {
        Box(Modifier.padding(top = if (top) 16.dp else 0.dp).width(28.dp)) { HintIcon(icon, hint, size = 22.dp) }
        Spacer(Modifier.width(12.dp))
        content()
    }
}

@Composable
private fun CountField(modifier: Modifier, icon: IconPair, hint: String, value: Int, total: Int?, lessHint: String, moreHint: String, onChange: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(28.dp)) { HintIcon(icon.of(value > 0), hint, size = 22.dp) }
        Spacer(Modifier.width(8.dp))
        Hint(total?.let { "$hint: $value of $it" } ?: "$hint: $value") {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$value", style = MaterialTheme.typography.titleLarge)
                total?.let { Text(" / $it", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(bottom = 2.dp)) }
            }
        }
        Spacer(Modifier.weight(1f))
        Hint(lessHint) { FilledTonalIconButton(onClick = { onChange(value - 1) }, enabled = value > 0, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.Remove, lessHint, Modifier.size(18.dp)) } }
        Spacer(Modifier.width(6.dp))
        Hint(moreHint) { FilledTonalIconButton(onClick = { onChange(value + 1) }, enabled = total == null || value < total, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.Add, moreHint, Modifier.size(18.dp)) } }
    }
}

/** A date as an outlined chip: the icon (tooltip "Started"), the date or a placeholder, and a clear button. */
@Composable
private fun IconDate(modifier: Modifier, icon: IconPair, hint: String, value: String?, placeholder: String, onClear: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(onClick = {}, shape = MaterialTheme.shapes.small, color = Color.Transparent, modifier = modifier.border(1.dp, cs.outline, MaterialTheme.shapes.small)) {
        Row(Modifier.padding(start = 10.dp, end = 2.dp).height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            HintIcon(icon.of(value != null), hint, size = 20.dp)
            Text(value ?: placeholder, style = MaterialTheme.typography.bodyLarge, color = if (value == null) cs.onSurfaceVariant else cs.onSurface, modifier = Modifier.weight(1f).padding(start = 10.dp), maxLines = 1)
            if (value != null) Hint("Clear the $hint date".lowercase().replaceFirstChar { it.uppercase() }) {
                IconButton(onClick = onClear, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.Close, "Clear", Modifier.size(18.dp)) }
            }
        }
    }
}

@Composable
private fun IconToggleChip(icon: IconPair, label: String, hint: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Hint(hint) {
        FilterChip(selected = on, onClick = { onChange(!on) }, label = { Text(label) }, leadingIcon = { Icon(icon.of(on), null, Modifier.size(18.dp)) })
    }
}

@Composable
private fun IconSwitchRow(icon: IconPair, title: String, subtitle: String?, on: Boolean, onChange: (Boolean) -> Unit) {
    IconRow(icon.of(on), title) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Switch(checked = on, onCheckedChange = onChange)
    }
}

@Composable
private fun RemoveButton() {
    Hint("Remove from Library (Undo in the snackbar)") {
        TextButton(onClick = {}, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
            Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(20.dp))
            Text("Remove", Modifier.padding(start = 6.dp))
        }
    }
}
