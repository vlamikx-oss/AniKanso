// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.ui.TonalChip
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
        ChipLines { links.forEach { link -> LinkChip(link, onClick = { onEvent(MediaEvent.LinkClicked(link.url)) }) } }
    }
}

/** The language is a short code to look at, and its name in the hint and for a screen reader. */
@Composable
private fun LinkChip(link: MediaLink, onClick: () -> Unit) {
    val language = link.language
    if (language.isNullOrBlank()) {
        TonalChip(link.site, onClick)
    } else {
        ControlHint(stringResource(Res.string.link_with_language, link.site, language)) { hint ->
            TonalChip(
                label = stringResource(Res.string.link_with_language, link.site, languageCode(language)),
                onClick = onClick,
                modifier = hint,
                isSpoken = false,
            )
        }
    }
}

/** Such as "JP" for "Japanese", or the [name] itself of a language that AniList has no link in yet. */
internal fun languageCode(name: String): String = LanguageCodes[name] ?: name

private val LanguageCodes = mapOf(
    "Chinese" to "CN",
    "English" to "EN",
    "French" to "FR",
    "German" to "DE",
    "Indonesian" to "ID",
    "Japanese" to "JP",
    "Korean" to "KR",
    "Portuguese" to "PT",
    "Spanish" to "ES",
    "Thai" to "TH",
)
