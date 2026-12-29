// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.DefaultDispatcherProvider
import dev.vlamikx.anikanso.core.database.NESTED_PAGE_SIZE
import dev.vlamikx.anikanso.core.database.pagedListLabel
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.testing.PagedList
import dev.vlamikx.anikanso.core.testing.showPaged
import dev.vlamikx.anikanso.feature.media.domain.MediaCharacter
import kotlinx.coroutines.delay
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
        val characters = graph.peopleOfTheFirstTitle().map { it.character }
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
        val id = graph.peopleOfTheFirstTitle().first().character.id
        graph.creditsRepository.person(PersonKind.CHARACTER, id, VoiceActorLanguage.JAPANESE).first { it.whole.isFresh }

        showPaged(graph.creditsRepository.media(PersonKind.CHARACTER, id, VoiceActorLanguage.JAPANESE)) {
            awaitItemsPast(2 * NESTED_PAGE_SIZE)
        }
    }

    @Test
    fun `a voice actor has two pages of titles and of characters`() = runSampleTest { graph ->
        val voiceActor = checkNotNull(graph.peopleOfTheFirstTitle().first().voiceActor).id
        val page = graph.creditsRepository.person(PersonKind.STAFF, voiceActor, VoiceActorLanguage.JAPANESE)
            .first { it.whole.isFresh }
        assertNotNull(page.info?.description)
        assertTrue(page.hasCharacters)

        showPaged(graph.creditsRepository.media(PersonKind.STAFF, voiceActor, VoiceActorLanguage.JAPANESE)) {
            awaitItemsPast(NESTED_PAGE_SIZE)
            assertEquals(items.distinctBy { it.media.id }, items)
        }
        // Counted before the list is shown: that loads the next page by itself, as the first one has few characters.
        val firstPage = graph.storedCharacters(voiceActor)
        assertTrue(firstPage > 0)
        showPaged(graph.creditsRepository.characters(voiceActor)) {
            awaitItemsPast(firstPage)
            assertEquals(items.distinctBy { it.character.id }, items)
        }
    }

    @Test
    fun `the studios of a title have titles`() = runSampleTest { graph ->
        for (studio in graph.studiosOfTheFirstTitle()) {
            val page = graph.creditsRepository.person(PersonKind.STUDIO, studio.id, VoiceActorLanguage.JAPANESE)
                .first { it.whole.isFresh }
            assertEquals(studio.name, page.person?.name?.full)
            assertNotNull(page.info?.favourites)
            showPaged(graph.creditsRepository.media(PersonKind.STUDIO, studio.id, VoiceActorLanguage.JAPANESE)) {
                awaitItemsPast(0)
            }
        }
    }

    /** How many characters of a voice actor are stored. Their list is there with or without adult titles, not both. */
    private suspend fun SampleGraph.storedCharacters(voiceActor: Int): Int = listOf(true, false).sumOf { showAdult ->
        database.pagedListDao().nextPosition(pagedListLabel("staff:$voiceActor:characters", showAdult))
    }

    /** Scrolls until there are more than [count] items. A [count] read from the list itself may be all there are. */
    private suspend fun PagedList<*>.awaitItemsPast(count: Int) {
        awaitLoadStates { items.isNotEmpty() }
        // The database works on real threads, which the test's clock doesn't wait for.
        while (items.size <= count) {
            scrollToEnd()
            withContext(DefaultDispatcherProvider.default) { delay(10.milliseconds) }
        }
    }

    private val Cached<*>.isFresh get() = this is Cached.Content && !refreshing

    private suspend fun SampleGraph.peopleOfTheFirstTitle(): List<MediaCharacter> =
        sections(SampleAnime.first, VoiceActorLanguage.JAPANESE).characters?.items.orEmpty()
}
