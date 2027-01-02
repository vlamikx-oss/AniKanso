// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import dev.vlamikx.anikanso.core.designsystem.component.ModalSheet
import dev.vlamikx.anikanso.core.designsystem.component.rememberModalSheetState
import dev.vlamikx.anikanso.core.navigation.SheetClosing
import dev.vlamikx.anikanso.core.navigation.SheetFrame

/**
 * The design system's sheet, with [modifier], around the entries that are one: `core:navigation` doesn't know Material.
 */
internal class AppSheet(private val modifier: Modifier = Modifier) : SheetFrame {

    @Composable
    override fun Sheet(closing: SheetClosing, onDismiss: () -> Unit, content: @Composable () -> Unit) {
        val state = rememberModalSheetState()
        SideEffect { closing.hideWith { state.hide() } }
        ModalSheet(onDismiss, modifier, state, content = content)
    }
}
