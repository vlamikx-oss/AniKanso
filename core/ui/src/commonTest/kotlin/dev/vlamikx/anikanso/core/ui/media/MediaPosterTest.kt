// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class MediaPosterTest {

    private val media = PreviewItems.first().media.copy(
        title = MediaTitle(romaji = "Tomoshibi", english = "Lantern", native = null),
        weightedScore = 87,
    )

    @Test
    fun aScreenReaderHearsTheTitleAndTheScoreInWords() = runComposeUiTest {
        setContent { AniKansoPreview { MediaPoster(media, titleLanguage = null) } }

        // The first one is the poster's own, which is the one that is read out. The other is the badge's.
        onNodeWithText("Tomoshibi").assertTextEquals("Tomoshibi")
            .assertContentDescriptionEquals("Tomoshibi, Average score: 87%", "Average score: 87%")
    }

    @Test
    fun withoutAScoreThereIsNoBadge() = runComposeUiTest {
        setContent { AniKansoPreview { MediaPoster(media.copy(weightedScore = null), titleLanguage = null) } }

        onNodeWithText("Tomoshibi").assertContentDescriptionEquals("Tomoshibi")
    }

    @Test
    fun theTitleIsInTheViewersLanguage() = runComposeUiTest {
        setContent { AniKansoPreview { MediaPoster(media, TitleLanguage.ENGLISH) } }

        onNodeWithText("Lantern").assertExists()
    }

    @Test
    fun aLabelIsReadBeforeTheTitle() = runComposeUiTest {
        setContent {
            AniKansoPreview { MediaPoster(media.copy(weightedScore = null), titleLanguage = null, label = "Prequel") }
        }

        onNodeWithText("Tomoshibi").assertTextEquals("Prequel", "Tomoshibi")
            .assertContentDescriptionEquals("Prequel, Tomoshibi")
    }

    @Test
    fun whoSpeaksTheCharacterOpensApartFromTheTitle() = runComposeUiTest {
        val voiceActor = PersonCard(PersonKind.STAFF, 1, PersonName(first = "Yui", last = "Hoshi", native = "星"))
        val opened = mutableListOf<String>()
        setContent {
            AniKansoPreview {
                MediaPoster(
                    media = media.copy(weightedScore = null),
                    titleLanguage = null,
                    label = "Main",
                    voiceActor = voiceActor,
                    nameLanguage = StaffNameLanguage.ROMAJI,
                    onVoiceActorClick = { opened += "voice actor" },
                    onClick = { opened += "title" },
                )
            }
        }

        onNodeWithText("Tomoshibi").assertTextEquals("Main", "Tomoshibi")
            .assertContentDescriptionEquals("Main, Tomoshibi").performClick()
        onNodeWithText("Hoshi Yui").assertContentDescriptionEquals("Voiced by Hoshi Yui")
            .assertHeightIsAtLeast(48.dp).performClick()

        assertEquals(listOf("title", "voice actor"), opened)
    }

    @Test
    fun aClickOpensIt() = runComposeUiTest {
        var clicks = 0
        setContent { AniKansoPreview { MediaPoster(media, titleLanguage = null, onClick = { clicks++ }) } }

        onNodeWithText("Tomoshibi").assertHasClickAction().performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun withNothingToOpenTheKeyboardStillReachesIt() = runComposeUiTest {
        setContent { AniKansoPreview { MediaPoster(media, titleLanguage = null) } }

        onNodeWithText("Tomoshibi").assertHasNoClickAction().requestFocus().assertIsFocused()
    }
}
