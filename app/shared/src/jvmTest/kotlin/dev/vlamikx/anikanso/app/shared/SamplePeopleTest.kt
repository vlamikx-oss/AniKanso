// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.DefaultDispatcherProvider
import dev.vlamikx.anikanso.core.database.NESTED_PAGE_SIZE
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.sample.partsOf
import dev.vlamikx.anikanso.core.testing.PagedList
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

/** What the Offline sample says of the characters, the staff and the studios of its titles. */
class SamplePeopleTest {

    @Test
    fun `each character of a page has one of its own`() = runSampleTest { graph ->
        val characters = graph.charactersOfTheFirstTitle()
        for (character in characters) {
            val page = graph.creditsRepository.person(PersonKind.CHARACTER, character.id, VoiceActorLanguage.JAPANESE)
                .first { it.whole.isFresh }
            assertEquals(character.name, page.person?.name)
            assertNotNull(page.info?.description)
        }
        assertTrue(characters.isNotEmpty())
    }

    @Test
    fun `the first character is in three pages of titles`() = runSampleTest { graph ->
        val id = graph.charactersOfTheFirstTitle().first().id
        graph.creditsRepository.person(PersonKind.CHARACTER, id, VoiceActorLanguage.JAPANESE).first { it.whole.isFresh }

        showPaged(graph.creditsRepository.media(PersonKind.CHARACTER, id, VoiceActorLanguage.JAPANESE)) {
            awaitItemsPast(2 * NESTED_PAGE_SIZE)
        }
    }

    @Test
    fun `a voice actor has two pages of titles and of characters`() = runSampleTest { graph ->
        val voiceActor = graph.sampleData.staff.first().id
        val page = graph.creditsRepository.person(PersonKind.STAFF, voiceActor, VoiceActorLanguage.JAPANESE)
            .first { it.whole.isFresh }
        assertNotNull(page.info?.description)
        assertTrue(page.hasCharacters)

        showPaged(graph.creditsRepository.media(PersonKind.STAFF, voiceActor, VoiceActorLanguage.JAPANESE)) {
            awaitItemsPast(NESTED_PAGE_SIZE)
            assertEquals(items.distinctBy { it.media.id }, items)
        }
        // AniList's pages have a character once for each title, and the app shows them once.
        val characters = graph.sampleData.partsOf(voiceActor).filterNot { it.media.card.isAdult }.map { it.character }
        assertTrue(characters.distinct().size > characters.take(NESTED_PAGE_SIZE).distinct().size)
        showPaged(graph.creditsRepository.characters(voiceActor)) {
            awaitItemsPast(characters.distinct().size - 1)
            assertEquals(characters.distinct(), items.map { it.character })
        }
    }

    @Test
    fun `each studio has titles`() = runSampleTest { graph ->
        for (studio in graph.sampleData.studios) {
            val page = graph.creditsRepository.person(PersonKind.STUDIO, studio.id, VoiceActorLanguage.JAPANESE)
                .first { it.whole.isFresh }
            assertEquals(studio, page.person)
            assertNotNull(page.info?.favourites)
            showPaged(graph.creditsRepository.media(PersonKind.STUDIO, studio.id, VoiceActorLanguage.JAPANESE)) {
                awaitItemsPast(0)
            }
        }
    }

    /** Scrolls until there are more than [count] items. */
    private suspend fun PagedList<*>.awaitItemsPast(count: Int) {
        awaitLoadStates { items.isNotEmpty() }
        // The database works on real threads, which the test's clock doesn't wait for.
        while (items.size <= count) {
            scrollToEnd()
            withContext(DefaultDispatcherProvider.default) { delay(10.milliseconds) }
        }
    }

    private val Cached<*>.isFresh get() = this is Cached.Content && !refreshing

    private suspend fun SampleGraph.charactersOfTheFirstTitle(): List<PersonCard> =
        mediaRepository.sections(SampleAnime.first, VoiceActorLanguage.JAPANESE)
            .filterIsInstance<Cached.Content<MediaSections>>()
            .first { !it.refreshing }.value.characters?.items.orEmpty().map { it.character }
}
