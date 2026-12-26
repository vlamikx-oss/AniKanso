// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.feature.media.domain.MediaLink
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.link_with_language
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.links
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.where_to_read
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.where_to_watch
import org.jetbrains.compose.resources.stringResource

/** The sites one can watch or read the title on. Nothing without any. */
@Composable
internal fun StreamingCard(
    type: MediaType,
    links: List<MediaLink>,
    onEvent: (MediaEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = if (type == MediaType.ANIME) Res.string.where_to_watch else Res.string.where_to_read
    LinkChips(stringResource(title), links.filter { it.isStreaming }, onEvent, modifier)
}

/** The other pages about the title. Nothing without any. */
@Composable
internal fun LinksCard(links: List<MediaLink>, onEvent: (MediaEvent) -> Unit, modifier: Modifier = Modifier) {
    LinkChips(stringResource(Res.string.links), links.filterNot { it.isStreaming }, onEvent, modifier)
}

@Composable
private fun LinkChips(
    title: String,
    links: List<MediaLink>,
    onEvent: (MediaEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (links.isEmpty()) return
    SectionCard(modifier, title) {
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
