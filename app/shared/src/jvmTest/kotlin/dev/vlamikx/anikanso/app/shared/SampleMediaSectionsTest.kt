// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.DefaultDispatcherProvider
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.testing.showPaged
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind
import dev.vlamikx.anikanso.feature.media.domain.MediaSections
import dev.vlamikx.anikanso.feature.media.domain.RankingPeriod
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/** What the pages of the sample's anime have to show further down. */
class SampleMediaSectionsTest {

    @Test
    fun `characters speak two languages, a staff member has two roles, and there are relations`() =
        runSampleTest { graph ->
            for (id in SampleAnime) {
                val japanese = graph.sections(id, VoiceActorLanguage.JAPANESE)
                val english = graph.sections(id, VoiceActorLanguage.ENGLISH)

                val voices = listOf(japanese, english)
                    .map { shown -> shown.characters?.items.orEmpty().map { it.voiceActor } }
                assertTrue(voices.all { voice -> voice.any { it != null } })
                assertNotEquals(voices.first(), voices.last())

                val (first, second) = japanese.staff?.items.orEmpty()
                assertEquals(first.person, second.person)
                assertNotEquals(first.role, second.role)

                val related = japanese.relations?.items.orEmpty().map { it.media.id }
                assertTrue(related.isNotEmpty())
                assertTrue(id !in related)

                val recommended = japanese.recommendations?.items.orEmpty().map { it.id }
                assertTrue(recommended.isNotEmpty())
                assertTrue(id !in recommended)
            }
        }

    @Test
    fun `the first title has more of everything than its page shows, and three pages of characters`() =
        runSampleTest { graph ->
            val id = SampleAnime.first
            val shown = graph.sections(id, VoiceActorLanguage.JAPANESE)
            val starts = listOf(shown.characters, shown.staff, shown.relations, shown.recommendations)
            assertEquals(listOf(true, true, true, true), starts.map { it?.hasMore })

            showPaged(graph.mediaRepository.list(id, MediaListKind.CHARACTERS, VoiceActorLanguage.JAPANESE)) {
                awaitLoadStates { items.isNotEmpty() }
                // The database works on real threads, which the test's clock doesn't wait for.
                while (items.last().position < 50) {
                    scrollToEnd()
                    withContext(DefaultDispatcherProvider.default) { delay(10.milliseconds) }
                }
            }
        }

    @Test
    fun `each has its places, and statuses and scores of many people`() = runSampleTest { graph ->
        for (id in SampleAnime) {
            val stats = graph.sections(id, VoiceActorLanguage.JAPANESE).stats
            assertTrue(stats?.rankings.orEmpty().any { it.period == RankingPeriod.AllTime })
            assertTrue(stats?.rankings.orEmpty().any { it.period is RankingPeriod.OfSeason })
            assertTrue(stats?.statuses.orEmpty().size > 3)
            assertTrue(stats?.scores.orEmpty().size > 3)
        }
    }

    private suspend fun SampleGraph.sections(mediaId: Int, voiceActors: VoiceActorLanguage): MediaSections {
        // Whoever sees the sections is on the page, which stores the title.
        mediaRepository.page(mediaId).first { it is Cached.Content && !it.refreshing }
        return mediaRepository.sections(mediaId, voiceActors)
            .filterIsInstance<Cached.Content<MediaSections>>()
            .first { !it.refreshing }.value
    }
}

/** A few of the sample's anime. */
internal val SampleAnime = 1_000_000_000..1_000_000_003
