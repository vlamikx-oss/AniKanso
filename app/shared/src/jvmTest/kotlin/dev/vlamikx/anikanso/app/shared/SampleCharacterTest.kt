// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.DefaultDispatcherProvider
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.testing.showPaged
import dev.vlamikx.anikanso.feature.media.domain.MediaSections
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/** What the Offline sample says of the characters in its titles. */
class SampleCharacterTest {

    @Test
    fun `each character of a page has one of its own`() = runSampleTest { graph ->
        val characters = graph.charactersOfTheFirstTitle()
        for (character in characters) {
            val page = graph.creditsRepository.character(character.id, VoiceActorLanguage.JAPANESE)
                .first { it.whole.isFresh }
            assertEquals(character.name, page.character?.name)
            assertNotNull(page.info?.description)
        }
        assertTrue(characters.isNotEmpty())
    }

    @Test
    fun `the first character is in three pages of titles`() = runSampleTest { graph ->
        val id = graph.charactersOfTheFirstTitle().first().id
        graph.creditsRepository.character(id, VoiceActorLanguage.JAPANESE).first { it.whole.isFresh }

        showPaged(graph.creditsRepository.characterMedia(id, VoiceActorLanguage.JAPANESE)) {
            awaitLoadStates { items.isNotEmpty() }
            // The database works on real threads, which the test's clock doesn't wait for.
            while (items.last().position < 50) {
                scrollToEnd()
                withContext(DefaultDispatcherProvider.default) { delay(10.milliseconds) }
            }
        }
    }

    private val Cached<*>.isFresh get() = this is Cached.Content && !refreshing

    private suspend fun SampleGraph.charactersOfTheFirstTitle(): List<PersonCard> =
        mediaRepository.sections(SampleAnime.first, VoiceActorLanguage.JAPANESE)
            .filterIsInstance<Cached.Content<MediaSections>>()
            .first { !it.refreshing }.value.characters?.items.orEmpty().map { it.character }
}
