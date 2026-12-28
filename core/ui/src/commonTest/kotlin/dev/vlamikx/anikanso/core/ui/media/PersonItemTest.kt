// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PersonItemTest {

    private val character = PersonCard(PersonKind.CHARACTER, 1, PersonName("Minato", last = "Shiosaki"))
    private val voiceActor = PersonCard(PersonKind.STAFF, 2, PersonName("Yui", last = "Hoshimachida"))
    private val opened = mutableListOf<String>()

    @Test
    fun theCharacterAndTheVoiceActorAreApart() = runComposeUiTest {
        show()

        onNodeWithContentDescription(CHARACTER).performClick()
        onNodeWithContentDescription(VOICE_ACTOR).performClick()

        assertEquals(listOf("character", "voice actor"), opened)
    }

    @Test
    fun theKeyboardReachesSomeoneWhoDoesNotOpen() = runComposeUiTest {
        show(opens = false)

        for (person in listOf(CHARACTER, VOICE_ACTOR)) {
            onNodeWithContentDescription(person).assertHasNoClickAction().requestFocus().assertIsFocused()
        }
    }

    @Test
    fun theVoiceActorFacesTheCharacterOrIsBelowWithLargeText() {
        for ((fontScale, isBeside) in listOf(1f to true, 2f to false)) {
            runComposeUiTest {
                show(fontScale = fontScale)

                val character = onNodeWithContentDescription(CHARACTER).getUnclippedBoundsInRoot()
                val voiceActor = onNodeWithContentDescription(VOICE_ACTOR).getUnclippedBoundsInRoot()
                if (isBeside) {
                    assertEquals(character.top, voiceActor.top)
                    assertTrue(voiceActor.left >= character.right)
                } else {
                    assertEquals(character.left, voiceActor.left)
                    assertTrue(voiceActor.top >= character.bottom)
                }
            }
        }
    }

    private fun ComposeUiTest.show(opens: Boolean = true, fontScale: Float = 1f) = setContent {
        CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale)) {
            AniKansoPreview {
                Box(Modifier.requiredWidth(360.dp)) {
                    PersonItem(
                        person = character,
                        nameLanguage = null,
                        role = "Main",
                        voiceActor = voiceActor,
                        voiceActorLanguage = "Japanese",
                        onClick = { opened += "character" }.takeIf { opens },
                        onVoiceActorClick = { opened += "voice actor" }.takeIf { opens },
                    )
                }
            }
        }
    }
}

private const val CHARACTER = "Minato Shiosaki, Main"
private const val VOICE_ACTOR = "Voiced by Yui Hoshimachida, Japanese"
