// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.vlamikx.anikanso.feature.media.domain.MediaLink
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.link_with_language
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.links
import org.jetbrains.compose.resources.stringResource

/** Where to watch or read the title, and other pages about it. Nothing without any. */
@Composable
internal fun LinksCard(links: List<MediaLink>, onEvent: (MediaEvent) -> Unit, modifier: Modifier = Modifier) {
    if (links.isEmpty()) return
    SectionCard(modifier, title = stringResource(Res.string.links)) {
        ChipLines {
            links.forEach { link ->
                val language = link.language
                TonalChip(
                    label = if (language.isNullOrBlank()) {
                        link.site
                    } else {
                        stringResource(Res.string.link_with_language, link.site, language)
                    },
                    onClick = { onEvent(MediaEvent.LinkClicked(link.url)) },
                )
            }
        }
    }
}
