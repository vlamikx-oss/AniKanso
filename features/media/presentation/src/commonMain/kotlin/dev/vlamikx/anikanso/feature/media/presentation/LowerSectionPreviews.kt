// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonImage
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.media.domain.MediaCharacter
import dev.vlamikx.anikanso.feature.media.domain.MediaSections
import dev.vlamikx.anikanso.feature.media.domain.MediaStaff
import dev.vlamikx.anikanso.feature.media.domain.RelatedMedia
import dev.vlamikx.anikanso.feature.media.domain.SectionStart

@FormFactorPreviews
@Composable
internal fun LowerSectionsPreview() {
    LowerPreview(LowerContent(PreviewSections))
}

@FormFactorPreviews
@Composable
internal fun LowerSectionsLoadingPreview() {
    LowerPreview(LowerContent())
}

/** In another language of the voice actors, whose characters couldn't be fetched. */
@FormFactorPreviews
@Composable
internal fun LowerSectionsFailedPreview() {
    LowerPreview(LowerContent(PreviewSections.copy(characters = null), LoadFailure.Offline))
}

@Composable
private fun LowerPreview(content: LowerContent) {
    CardPreview { LowerSections(content, MediaType.ANIME, rememberScrollState(), onEvent = {}) }
}

private fun previewPerson(kind: PersonKind, first: String, last: String?, hasPicture: Boolean = true) = PersonCard(
    kind = kind,
    id = first.length,
    name = PersonName(first = first, last = last),
    image = if (hasPicture) PersonImage(medium = PREVIEW_URL, large = PREVIEW_URL) else null,
)

/** Titles with a short name, a long one, no score, and an adult one. */
internal val PreviewTitles = listOf(
    PreviewMedia.copy(id = 5, title = MediaTitle("Hoshizora Kissa", null, null)),
    PreviewMedia.copy(id = 6, title = MediaTitle("The Clockmaker Who Mended a Hundred Rainy Afternoons", null, null)),
    PreviewMedia.copy(id = 7, weightedScore = null),
    PreviewMedia.copy(id = 8, title = MediaTitle("Mayonaka", null, null), isAdult = true),
)

private val PreviewVoice = previewPerson(PersonKind.STAFF, "Yui", "Hoshimachida")

internal val PreviewSections = MediaSections(
    characters = SectionStart(
        listOf(
            MediaCharacter(previewPerson(PersonKind.CHARACTER, "Minato", "Shiosaki"), CharacterRole.MAIN, PreviewVoice),
            MediaCharacter(previewPerson(PersonKind.CHARACTER, "Orochi", null), CharacterRole.MAIN, voiceActor = null),
            MediaCharacter(
                previewPerson(PersonKind.CHARACTER, "Isolde", "Quillfeather-Montgomery", hasPicture = false),
                CharacterRole.SUPPORTING,
                PreviewVoice,
            ),
            MediaCharacter(previewPerson(PersonKind.CHARACTER, "Poppo", null), CharacterRole.BACKGROUND, PreviewVoice),
        ),
        hasMore = true,
    ),
    staff = listOf("Director", "Key Animation (eps 3, 7)", "Theme Song Performance (OP1, OP2)").map {
        MediaStaff(previewPerson(PersonKind.STAFF, "Harumichi", "Tokunoe"), it)
    }.let { SectionStart(it, hasMore = true) },
    relations = SectionStart(
        listOf(
            RelatedMedia(
                PreviewMedia.copy(id = 2, type = MediaType.MANGA, nextAiringEpisode = null),
                MediaRelation.SOURCE,
            ),
            RelatedMedia(
                PreviewMedia.copy(id = 3, title = MediaTitle("Yūbinkyoku: Mada Todokanai Tegami", null, null)),
                MediaRelation.SIDE_STORY,
            ),
            RelatedMedia(PreviewMedia.copy(id = 4, weightedScore = null, isAdult = true), MediaRelation.OTHER),
        ),
    ),
    recommendations = SectionStart(PreviewTitles, hasMore = true),
    titleLanguage = TitleLanguage.ENGLISH,
    nameLanguage = StaffNameLanguage.ROMAJI_WESTERN,
)
