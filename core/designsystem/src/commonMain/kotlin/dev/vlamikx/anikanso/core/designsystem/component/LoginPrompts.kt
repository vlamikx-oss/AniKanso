// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.generated.resources.Res
import dev.vlamikx.anikanso.core.designsystem.generated.resources.lapsed_banner
import dev.vlamikx.anikanso.core.designsystem.generated.resources.log_in
import dev.vlamikx.anikanso.core.designsystem.generated.resources.log_in_with_anilist
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Shown to a Guest where a screen needs a Viewer. [title] and [line] are the screen's own, and say what logging in
 * gives there. [secondaryAction] is something a Guest can do instead.
 */
@Composable
fun LoginCard(
    title: String,
    line: String,
    onLogIn: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryAction: LabeledAction? = null,
) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = colors.surfaceContainer) {
        Column(
            modifier = Modifier.padding(AniKansoTheme.spacing.large),
            verticalArrangement = Arrangement.spacedBy(CardGap),
        ) {
            Surface(shape = MaterialTheme.shapes.medium, color = colors.primaryContainer) {
                Box(Modifier.size(TileSize), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Profile.painter(filled = true), contentDescription = null)
                }
            }
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(line, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            // The second button moves below the first where the two don't fit, as with a large font.
            WrappingRow(spacing = AniKansoTheme.spacing.small) {
                Button(onClick = onLogIn, modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)) {
                    Text(stringResource(Res.string.log_in_with_anilist))
                }
                if (secondaryAction != null) {
                    OutlinedButton(secondaryAction.onClick, Modifier.pointerHoverIcon(PointerIcon.Hand)) {
                        Text(secondaryAction.label)
                    }
                }
            }
        }
    }
}

/**
 * A screen's whole content for a Guest: its [LoginCard], in a column that scrolls where the card doesn't fit.
 * [contentPadding] is what the screen's scaffold gives.
 */
@Composable
fun LoginPage(
    title: String,
    line: String,
    onLogIn: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    secondaryAction: LabeledAction? = null,
) {
    CenteredPane(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding)) {
        LoginCard(
            title = title,
            line = line,
            onLogIn = onLogIn,
            modifier = Modifier.padding(AniKansoTheme.spacing.medium),
            secondaryAction = secondaryAction,
        )
    }
}

/**
 * Asks a Viewer whose Session lapsed to log in again. It is quiet: the Library below it still works. [line] says what the
 * login is needed for.
 */
@Composable
fun LapsedBanner(
    onLogIn: () -> Unit,
    modifier: Modifier = Modifier,
    line: String = stringResource(Res.string.lapsed_banner),
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(
                start = AniKansoTheme.spacing.medium,
                top = AniKansoTheme.spacing.small,
                end = AniKansoTheme.spacing.small,
                bottom = AniKansoTheme.spacing.small,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = line,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
            FilledTonalButton(onClick = onLogIn, modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)) {
                Text(stringResource(Res.string.log_in))
            }
        }
    }
}

private val CardGap = 12.dp
private val TileSize = 48.dp

@FormFactorPreviews
@Composable
internal fun LoginCardPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            CenteredPane {
                Column(
                    modifier = Modifier.padding(AniKansoTheme.spacing.medium),
                    verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
                ) {
                    LoginCard(
                        title = PREVIEW_HOME_TITLE,
                        line = "Log in to see what’s next in your Library and what airs today.",
                        onLogIn = {},
                        secondaryAction = LabeledAction("Browse Discover", onClick = {}),
                    )
                    LoginCard(
                        title = PREVIEW_LIBRARY_TITLE,
                        line = "Track what you watch and read, and keep your AniList lists with you, even offline.",
                        onLogIn = {},
                    )
                }
            }
        }
    }
}

@FormFactorPreviews
@Composable
internal fun LoginPagePreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            LoginPage(
                title = PREVIEW_LIBRARY_TITLE,
                line = "Track what you watch and read.",
                onLogIn = {},
                contentPadding = PaddingValues(),
            )
        }
    }
}

private const val PREVIEW_HOME_TITLE = "Your shows, ready to continue"
private const val PREVIEW_LIBRARY_TITLE = "Your Library"

@FormFactorPreviews
@Composable
internal fun LapsedBannerPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            CenteredPane { LapsedBanner(onLogIn = {}, modifier = Modifier.padding(AniKansoTheme.spacing.medium)) }
        }
    }
}
