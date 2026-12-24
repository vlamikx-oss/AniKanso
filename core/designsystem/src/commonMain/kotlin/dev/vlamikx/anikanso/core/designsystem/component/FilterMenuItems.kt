// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews

@Composable
internal fun SingleChoiceItem(text: String, isSelected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text) },
        onClick = onClick,
        modifier = Modifier.semantics {
            role = Role.RadioButton
            selected = isSelected
        },
        trailingIcon = if (isSelected) {
            { Icon(AppIcons.Done.painter(), contentDescription = null) }
        } else {
            null
        },
    )
}

@Composable
internal fun MultiChoiceItem(text: String, isTicked: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text) },
        onClick = onClick,
        modifier = Modifier.semantics {
            role = Role.Checkbox
            toggleableState = ToggleableState(isTicked)
        },
        leadingIcon = { Checkbox(checked = isTicked, onCheckedChange = null) },
    )
}

/** What the two kinds of menu have in them: a preview can't draw a menu that is open. */
@FormFactorPreviews
@Composable
internal fun FilterMenusPreview() {
    AniKansoPreview {
        Surface {
            Column {
                SingleChoiceItem("Popularity", isSelected = true, onClick = {})
                SingleChoiceItem("Score", isSelected = false, onClick = {})
                MultiChoiceItem("TV", isTicked = true, onClick = {})
                MultiChoiceItem("Not yet released", isTicked = false, onClick = {})
            }
        }
    }
}
