// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.feature.media.domain.MediaSections
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** What the pages of the sample's anime have to show further down. */
class SampleMediaSectionsTest {

    @Test
    fun `characters speak two languages, a staff member has two roles, and there are relations`() =
        runSampleTest { graph ->
            for (id in SampleAnime) {
                val japanese = graph.sections(id, VoiceActorLanguage.JAPANESE)
                val english = graph.sections(id, VoiceActorLanguage.ENGLISH)

                val voices = listOf(japanese, english).map { shown -> shown.characters.orEmpty().map { it.voiceActor } }
                assertTrue(voices.all { voice -> voice.any { it != null } })
                assertNotEquals(voices.first(), voices.last())

                val (first, second) = japanese.staff.orEmpty()
                assertEquals(first.person, second.person)
                assertNotEquals(first.role, second.role)

                val related = japanese.relations.orEmpty().map { it.media.id }
                assertTrue(related.isNotEmpty())
                assertTrue(id !in related)
            }
        }

    private suspend fun SampleGraph.sections(mediaId: Int, voiceActors: VoiceActorLanguage): MediaSections =
        mediaRepository.sections(mediaId, voiceActors)
            .filterIsInstance<Cached.Content<MediaSections>>()
            .first { !it.refreshing }.value
}

/** A few of the sample's anime. */
private val SampleAnime = 1_000_000_000..1_000_000_003
