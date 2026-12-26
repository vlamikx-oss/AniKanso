// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.TestTimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class SampleMediaSectionsTest {

    private val sample = SampleData(TestStart, TestTimeZone)
    private val anime = sample.media.filter { it.card.type == MediaType.ANIME }

    @Test
    fun everyAnimeSpeaksTwoLanguages() {
        for (title in anime) {
            val (japanese, english) = listOf(VoiceActorLanguage.JAPANESE, VoiceActorLanguage.ENGLISH).map { language ->
                sample.sectionsOf(title, language).characters.items.map { it.voiceActor }
            }
            assertTrue(japanese.none { it == null })
            assertTrue(english.any { it != null })
            assertNotEquals(japanese, english)
        }
    }

    @Test
    fun aStaffMemberHasTwoRoles() {
        for (title in sample.media) {
            val (first, second) = sample.sectionsOf(title, VoiceActorLanguage.JAPANESE).staff.items
            assertEquals(first.card, second.card)
            assertNotEquals(first.role, second.role)
        }
    }

    @Test
    fun everyTitleHasRelationsAndNoneToItself() {
        for (title in sample.media) {
            val related = sample.sectionsOf(title, VoiceActorLanguage.JAPANESE).relations.map { it.card.id }
            assertTrue(related.isNotEmpty())
            assertTrue(title.card.id !in related)
        }
    }
}
