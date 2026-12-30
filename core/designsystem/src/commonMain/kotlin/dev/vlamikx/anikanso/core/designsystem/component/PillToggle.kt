// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.popping
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme

/**
 * An [IconToggle] with a [value] beside it in a tonal pill, such as the Favourite heart and how many people have it.
 * [hint] says both in words. Without a value it is the icon alone.
 */
@Composable
fun PillToggle(
    icon: AppIcons,
    value: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val ground by animateColorAsState(
        when {
            !enabled -> colors.onSurface.copy(alpha = DISABLED_GROUND_ALPHA)
            checked -> colors.primaryContainer
            else -> colors.surfaceContainerHighest
        },
        effects,
    )
    val content by animateColorAsState(if (checked) colors.onPrimaryContainer else colors.onSurfaceVariant, effects)
    val textStyle = MaterialTheme.typography.labelLarge
    ControlHint(hint, modifier) { label ->
        Surface(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = label.semantics { role = Role.Checkbox }.pointerHoverIcon(PointerIcon.Hand),
            enabled = enabled,
            shape = CircleShape,
            color = ground,
            contentColor = if (enabled) content else colors.onSurface.copy(alpha = DISABLED_ALPHA),
        ) {
            Row(
                modifier = Modifier.heightIn(min = PillHeight).padding(horizontal = AniKansoTheme.spacing.medium),
                horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = icon.painter(filled = checked),
                    contentDescription = null,
                    modifier = Modifier
                        .size(with(LocalDensity.current) { textStyle.lineHeight.toDp() })
                        .popping(checked),
                )
                if (value != null) Text(value, Modifier.clearAndSetSemantics {}, style = textStyle)
            }
        }
    }
}

private val PillHeight = 36.dp

/** Material's, for the container of what is disabled. */
private const val DISABLED_GROUND_ALPHA = 0.1f

@FormFactorPreviews
@Composable
internal fun PillTogglePreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.padding(AniKansoTheme.spacing.medium),
                horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
                verticalAlignment = Alignment.Top,
            ) {
                PillToggle(AppIcons.Favourite, "23k", checked = false, onCheckedChange = {}, hint = "Favourite")
                PillToggle(AppIcons.Favourite, "23k", checked = true, onCheckedChange = {}, hint = "Favourite")
                PillToggle(AppIcons.Favourite, "8", true, onCheckedChange = {}, hint = "Favourite", enabled = false)
            }
        }
    }
}
