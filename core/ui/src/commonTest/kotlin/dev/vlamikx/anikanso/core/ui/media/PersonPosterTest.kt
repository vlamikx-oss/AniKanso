// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PersonPosterTest {

    private val character =
        PersonCard(PersonKind.CHARACTER, 1, PersonName("Minato", last = "Shiosaki", native = "潮崎 湊"))
    private val voiceActor =
        PersonCard(PersonKind.STAFF, 2, PersonName("Yui", last = "Hoshimachida", native = "星町田 ゆい"))

    @Test
    fun aScreenReaderHearsTheNameTheRoleAndTheVoiceInTheViewersLanguage() = runComposeUiTest {
        setContent {
            AniKansoPreview {
                PersonPoster(character, StaffNameLanguage.ROMAJI, role = "Main", voiceActor = voiceActor)
            }
        }

        onNodeWithContentDescription("Shiosaki Minato, Main").assertExists()
        onNodeWithContentDescription("Voiced by Hoshimachida Yui").assertExists()
    }

    @Test
    fun thePostersOfARowAreAsTallAsEachOther() = runComposeUiTest {
        setContent {
            // Where the name of a voice actor is taller than the face.
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
                AniKansoPreview {
                    Row {
                        val long = character.copy(name = PersonName("Isolde", last = "Quillfeather-Montgomery"))
                        PersonPoster(character, null, "Main", Modifier.testTag("a"), voiceActor)
                        PersonPoster(long, null, "Sound Direction, Music", Modifier.testTag("b"), hasVoiceActors = true)
                        PersonPoster(character, null, role = null, Modifier.testTag("c"), hasVoiceActors = true)
                        PersonPosterPlaceholder(hasVoiceActors = true, Modifier.testTag("d"))
                    }
                }
            }
        }

        val heights = listOf("a", "b", "c", "d").map { tag ->
            onNodeWithTag(tag).getUnclippedBoundsInRoot().let { it.bottom - it.top }
        }
        assertEquals(1, heights.distinct().size, "$heights")
    }

    @Test
    fun aClickOpensItAndTheKeyboardReachesItWithout() = runComposeUiTest {
        var clicks = 0
        var voiceActorClicks = 0
        setContent {
            AniKansoPreview {
                Row {
                    PersonPoster(
                        character,
                        null,
                        "Main",
                        voiceActor = voiceActor,
                        onVoiceActorClick = { voiceActorClicks++ },
                        onClick = { clicks++ },
                    )
                    PersonPoster(voiceActor, null, "Music")
                }
            }
        }

        onNodeWithContentDescription("Minato Shiosaki, Main").assertHasClickAction().performClick()
        assertEquals(1, clicks)
        onNodeWithContentDescription("Voiced by Yui Hoshimachida").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1 to 1, clicks to voiceActorClicks)
        onNodeWithContentDescription("Yui Hoshimachida, Music").assertHasNoClickAction()
            .requestFocus().assertIsFocused()
    }
}
