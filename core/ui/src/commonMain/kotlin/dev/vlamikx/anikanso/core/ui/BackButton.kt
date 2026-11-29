// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import dev.vlamikx.anikanso.core.designsystem.component.Tooltip
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.arrow_back
import dev.vlamikx.anikanso.core.resources.generated.resources.navigate_back
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The arrow at the start of a top bar that leaves the screen. Desktop has no system back gesture or button, so a
 * screen the user can leave needs it there.
 *
 * [AppShortcuts.Back] does the same while the button is shown, and its tooltip names that shortcut.
 */
@Composable
fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    KeyboardShortcutAction(AppShortcuts.Back, onClick)
    val label = stringResource(Res.string.navigate_back)
    Tooltip(withShortcut(label, AppShortcuts.Back), modifier = modifier) {
        IconButton(onClick = onClick, modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)) {
            Icon(painterResource(Res.drawable.arrow_back), contentDescription = label)
        }
    }
}
