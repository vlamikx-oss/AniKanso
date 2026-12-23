// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.component.WrappingRow
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.swatchColor
import dev.vlamikx.anikanso.feature.settings.domain.ColorSetting
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.color_blue
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.color_green
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.color_orange
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.color_pink
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.color_purple
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.color_red
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.color_teal
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.color_vermilion
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.color_wallpaper
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.color_yellow
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A swatch for each colour the app can take, on as many lines as they need. [wallpaper] is the wallpaper's colour, or
 * null where the app can't have it: that swatch is left out then, and vermilion shows as [picked] in its place.
 */
@Composable
internal fun ColorSwatches(
    picked: ColorSetting,
    wallpaper: Color?,
    onPick: (ColorSetting) -> Unit,
    modifier: Modifier = Modifier,
) {
    val drawn = picked.toColorSource().resolve(dynamicColorAvailable = wallpaper != null)
    WrappingRow(
        modifier = modifier.padding(horizontal = AniKansoTheme.spacing.medium).selectableGroup(),
        spacing = AniKansoTheme.spacing.extraSmall,
    ) {
        ColorSetting.entries.forEach { setting ->
            val source = setting.toColorSource()
            val color = if (setting == ColorSetting.Wallpaper) wallpaper else source.swatchColor()
            if (color != null) {
                Swatch(
                    name = stringResource(setting.label),
                    color = color,
                    selected = source == drawn,
                    onClick = { onPick(setting) },
                )
            }
        }
    }
}

/** A disc of [color]. The picked one has a ring and a check mark, so that it doesn't take a sense of colour to see. */
@Composable
private fun Swatch(name: String, color: Color, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    ControlHint(name) { label ->
        Surface(
            selected = selected,
            onClick = onClick,
            modifier = label.semantics { role = Role.RadioButton }.pointerHoverIcon(PointerIcon.Hand),
            shape = CircleShape,
            color = color,
            border = if (selected) BorderStroke(RingWidth, colors.onSurface) else null,
        ) {
            Box(Modifier.size(SwatchSize), contentAlignment = Alignment.Center) {
                // On a disc of its own: the colours are light and dark, and the mark has to be seen on each.
                if (selected) {
                    Surface(shape = CircleShape, color = colors.surface, contentColor = colors.onSurface) {
                        Icon(AppIcons.Done.painter(), contentDescription = null, modifier = Modifier.size(MarkSize))
                    }
                }
            }
        }
    }
}

private val SwatchSize = 40.dp
private val MarkSize = 20.dp
private val RingWidth = 2.dp

private val ColorSetting.label: StringResource
    get() = when (this) {
        ColorSetting.Wallpaper -> Res.string.color_wallpaper
        ColorSetting.Vermilion -> Res.string.color_vermilion
        ColorSetting.Red -> Res.string.color_red
        ColorSetting.Orange -> Res.string.color_orange
        ColorSetting.Yellow -> Res.string.color_yellow
        ColorSetting.Green -> Res.string.color_green
        ColorSetting.Teal -> Res.string.color_teal
        ColorSetting.Blue -> Res.string.color_blue
        ColorSetting.Purple -> Res.string.color_purple
        ColorSetting.Pink -> Res.string.color_pink
    }
