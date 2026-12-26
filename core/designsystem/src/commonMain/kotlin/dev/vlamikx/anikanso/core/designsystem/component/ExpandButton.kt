// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme

/**
 * Unfolds more of what it stands below, and folds it again: an arrow down, or up once [isExpanded]. It is as wide as
 * what it belongs to, so that either thumb reaches it. [label] says what a tap does. Where that is plain, such as below
 * a text that is cut off, the arrow can stand alone without [showsLabel], and the label is its hint.
 */
@Composable
fun ExpandButton(
    label: String,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    showsLabel: Boolean = true,
) {
    if (showsLabel) {
        ExpandRow(label, isExpanded, onToggle, modifier)
    } else {
        ControlHint(label, modifier) { hint -> ExpandRow(label = null, isExpanded, onToggle, hint) }
    }
}

@Composable
private fun ExpandRow(label: String?, isExpanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val turn by animateFloatAsState(if (isExpanded) HALF_TURN else 0f, MaterialTheme.motionScheme.defaultSpatialSpec())
    val color = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = LocalMinimumInteractiveComponentSize.current)
            .clip(MaterialTheme.shapes.small)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(role = Role.Button, onClick = onToggle)
            .padding(horizontal = AniKansoTheme.spacing.small),
        horizontalArrangement = Arrangement.spacedBy(
            AniKansoTheme.spacing.extraSmall,
            Alignment.CenterHorizontally,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (label != null) Text(label, color = color, style = MaterialTheme.typography.labelLarge)
        Icon(
            AppIcons.Expand.painter(),
            contentDescription = null,
            modifier = Modifier.graphicsLayer { rotationZ = turn },
            tint = color,
        )
    }
}

private const val HALF_TURN = 180f

/** With a label and without, folded and unfolded. */
@FormFactorPreviews
@Composable
internal fun ExpandButtonPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.padding(AniKansoTheme.spacing.medium)) {
                for (isExpanded in listOf(false, true)) {
                    ExpandButton(if (isExpanded) "Less info" else "More info", isExpanded, onToggle = {})
                    ExpandButton("Synopsis", isExpanded, onToggle = {}, showsLabel = false)
                }
            }
        }
    }
}
