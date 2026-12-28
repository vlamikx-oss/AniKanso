// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.component.ContextMenuItem
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.edit_entry
import org.jetbrains.compose.resources.stringResource

/** Opens the sheet of a title's entry, which only a Viewer has. */
@Composable
fun editEntry(canEdit: Boolean, onEdit: () -> Unit): ContextMenuItem? =
    if (canEdit) ContextMenuItem(stringResource(Res.string.edit_entry), onEdit) else null
