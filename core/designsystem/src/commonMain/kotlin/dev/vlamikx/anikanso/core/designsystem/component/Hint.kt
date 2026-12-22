// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme

/**
 * Names the icon-led value in [content], such as "Episode 9 of 12" for an icon and "9 / 12". The one [text] is its
 * [Tooltip], on hover or a long press, and what a screen reader says in place of everything in [content].
 *
 * [content] can't be a control, whose click a screen reader would lose: use [ControlHint] for one.
 */
@Composable
fun Hint(text: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    KeepTouchesInside {
        Tooltip(text, modifier.clearAndSetSemantics { contentDescription = text }, content)
    }
}

/**
 * Names the one icon-only or terse control in [control], such as "Watched episode 10" for a "+1" button. The one [text]
 * is its [Tooltip], on hover, keyboard focus or a long press, and its label for a screen reader, which still gets the
 * control's role, state and click.
 *
 * Pass the modifier that [control] gets to the button, and keep what the button draws silent: an icon with no
 * `contentDescription`, a text with `Modifier.clearAndSetSemantics {}`.
 */
@Composable
fun ControlHint(text: String, modifier: Modifier = Modifier, control: @Composable (label: Modifier) -> Unit) {
    Tooltip(text, modifier) { control(Modifier.semantics { contentDescription = text }) }
}

@FormFactorPreviews
@Composable
internal fun HintPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.padding(AniKansoTheme.spacing.medium),
                verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
            ) {
                Hint("Liked") { Icon(AppIcons.Liked.painter(), contentDescription = null) }
                ControlHint("Inbox · 3 new") { label ->
                    IconButton(onClick = {}, modifier = label) {
                        Icon(AppIcons.Inbox.painter(), contentDescription = null)
                    }
                }
                ControlHint("Watched episode 10") { label ->
                    FilledTonalButton(onClick = {}, modifier = label) {
                        Text("+1", Modifier.clearAndSetSemantics {})
                    }
                }
            }
        }
    }
}
