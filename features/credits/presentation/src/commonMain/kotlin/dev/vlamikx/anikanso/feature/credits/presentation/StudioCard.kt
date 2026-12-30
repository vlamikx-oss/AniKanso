// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.Placeholder
import dev.vlamikx.anikanso.core.designsystem.motion.Appearing
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.nameIn
import dev.vlamikx.anikanso.core.ui.HeartButton
import dev.vlamikx.anikanso.core.ui.HeartState
import dev.vlamikx.anikanso.core.ui.PageTitle
import dev.vlamikx.anikanso.core.ui.compactCount
import dev.vlamikx.anikanso.core.ui.onBottom
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.favourite_count
import org.jetbrains.compose.resources.pluralStringResource

/** The name of the [studio], its [favourites] and the [heart] of a Viewer, or the placeholders of the first two. */
@Composable
internal fun StudioCard(
    studio: PersonCard?,
    favourites: Int?,
    heart: HeartState?,
    onEvent: (PersonEvent) -> Unit,
    onNameBottom: (Float) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        val gap = Arrangement.spacedBy(AniKansoTheme.spacing.extraSmall)
        if (studio == null) {
            // The titles below say that something is loading.
            Column(Modifier.padding(AniKansoTheme.spacing.medium).clearAndSetSemantics {}, verticalArrangement = gap) {
                // As tall as the name, so that the titles don't move once it is there.
                Box(Modifier.height(LocalMinimumInteractiveComponentSize.current), Alignment.CenterStart) {
                    NamePlaceholder()
                }
                FavouritesPlaceholder()
            }
        } else {
            Row(
                modifier = Modifier.padding(AniKansoTheme.spacing.medium),
                horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = gap) {
                    PageTitle(
                        // A studio's name is the same in every language.
                        text = studio.nameIn(language = null),
                        onClick = { onEvent(PersonEvent.OpenOnAniListClicked) },
                        modifier = Modifier.onBottom(onNameBottom),
                    )
                    Appearing(favourites) { Favourites(it) }
                }
                Appearing(heart) { HeartButton(it, onClick = { onEvent(PersonEvent.HeartClicked) }) }
            }
        }
    }
}

@Composable
internal fun Favourites(count: Int, modifier: Modifier = Modifier) {
    Text(
        text = favouriteCount(count),
        modifier = modifier,
        style = MaterialTheme.typography.labelLarge,
    )
}

/** Such as "23k favourites". */
@Composable
internal fun favouriteCount(count: Int): String =
    pluralStringResource(Res.plurals.favourite_count, count, compactCount(count))

@Composable
internal fun NamePlaceholder(modifier: Modifier = Modifier) = Placeholder(modifier.size(width = 160.dp, height = 22.dp))

@Composable
private fun FavouritesPlaceholder() = Placeholder(Modifier.padding(vertical = 3.dp).size(width = 96.dp, height = 14.dp))
