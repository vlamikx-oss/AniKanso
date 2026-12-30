// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.popping
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme

/**
 * An icon that is on or off, such as the Favourite heart: outlined while off, filled while [checked]. [hint] names it,
 * and a screen reader adds whether it is on, so the text doesn't. It pops when that changes. On a ground of another colour,
 * pass that ground's [color] and [checkedColor].
 */
@Composable
fun IconToggle(
    icon: AppIcons,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    checkedColor: Color = MaterialTheme.colorScheme.primary,
) {
    ControlHint(hint, modifier) { label ->
        // Without a container it looks like `IconToggleButton`. That one doesn't take over the tooltip's long press, so
        // a screen reader would stop on the tooltip's anchor first, which has no name.
        FilledIconToggleButton(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = label.pointerHoverIcon(PointerIcon.Hand),
            enabled = enabled,
            colors = IconButtonDefaults.filledIconToggleButtonColors(
                containerColor = Color.Transparent,
                contentColor = color,
                disabledContainerColor = Color.Transparent,
                disabledContentColor = color.copy(alpha = DISABLED_ALPHA),
                checkedContainerColor = Color.Transparent,
                checkedContentColor = checkedColor,
            ),
        ) {
            Icon(icon.painter(filled = checked), contentDescription = null, Modifier.popping(checked))
        }
    }
}

/** Material's, for what is disabled. */
internal const val DISABLED_ALPHA = 0.38f

@FormFactorPreviews
@Composable
internal fun IconTogglePreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            Row(Modifier.padding(AniKansoTheme.spacing.medium)) {
                IconToggle(AppIcons.Favourite, checked = false, onCheckedChange = {}, hint = "Favourite")
                IconToggle(AppIcons.Favourite, checked = true, onCheckedChange = {}, hint = "Favourite")
                IconToggle(AppIcons.Private, checked = true, onCheckedChange = {}, hint = "Private", enabled = false)
            }
        }
    }
}
