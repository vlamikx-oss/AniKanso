// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.vlamikx.anikanso.core.designsystem.component.ContextMenuItem
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.TitleLanguage
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class CatalogueCardTest {

    private val anime = PreviewItems.first().media.copy(
        title = MediaTitle(romaji = "Tomoshibi", english = "Lantern", native = null),
        format = MediaFormat.TV,
        startYear = 2013,
        episodes = 25,
        weightedScore = 85,
        genres = listOf("Action", "Drama", "Fantasy", "Mystery"),
    )

    @Test
    fun aStandardCardSaysTheFactsAndThreeGenres() = runComposeUiTest {
        show(anime, ListLayout.Standard)

        assertEquals(
            listOf("Tomoshibi", "TV\u00A0· 2013\u00A0· 25 episodes", "Action\u00A0· Drama\u00A0· Fantasy"),
            texts(),
        )
        onNodeWithText("Tomoshibi").assertContentDescriptionEquals("Average score: 85%")
    }

    @Test
    fun aCompactOneLeavesOutTheLengthAndTheGenres() = runComposeUiTest {
        show(anime, ListLayout.Compact)

        assertEquals(listOf("Tomoshibi", "TV\u00A0· 2013"), texts())
        onNodeWithText("Tomoshibi").assertContentDescriptionEquals("Average score: 85%")
    }

    @Test
    fun whatAniListDoesNotKnowIsLeftOut() = runComposeUiTest {
        val unknown = anime.copy(
            format = null,
            startYear = null,
            episodes = null,
            weightedScore = null,
            genres = emptyList(),
        )
        show(unknown, ListLayout.Standard)

        assertEquals(listOf("Tomoshibi"), texts())
        onNodeWithText("Tomoshibi").assertContentDescriptionEquals()
    }

    @Test
    fun aMangaIsAsLongAsItsChapters() = runComposeUiTest {
        val manga = anime.copy(type = MediaType.MANGA, format = MediaFormat.ONE_SHOT, episodes = null, chapters = 1)
        show(manga, ListLayout.Standard)

        assertEquals("One Shot\u00A0· 2013\u00A0· 1 chapter", texts()[1])
    }

    @Test
    fun aRankComesFirstInBothLayouts() = runComposeUiTest {
        setContent {
            AniKansoPreview {
                CatalogueCard(anime, TitleLanguage.ENGLISH, ListLayout.Standard, rank = 7)
                CatalogueCard(anime, TitleLanguage.ROMAJI, ListLayout.Compact, rank = 100)
            }
        }

        assertEquals(listOf("#7", "Lantern"), texts("Lantern").take(2))
        assertEquals(listOf("#100", "Tomoshibi"), texts("Tomoshibi").take(2))
    }

    @Test
    fun theStatusComesLastInTheWordOfItsType() = runComposeUiTest {
        setContent {
            AniKansoPreview {
                for (layout in ListLayout.entries) {
                    CatalogueCard(anime, titleLanguage = null, layout, status = MediaListStatus.CURRENT)
                }
                MediaPoster(anime.copy(type = MediaType.MANGA), titleLanguage = null, status = MediaListStatus.CURRENT)
            }
        }

        val cards = onAllNodes(hasText("Watching"))
        cards.assertCountEquals(2)
        for (card in cards.fetchSemanticsNodes()) {
            assertEquals("Watching", card.config[SemanticsProperties.Text].last().text)
        }
        // The poster says it all in its name, wherever the window cuts it off.
        onNodeWithContentDescription("Tomoshibi, Average score: 85%, Reading").assertExists()
    }

    @Test
    fun aLongPressDoesItsItemAtOnceInBothLayouts() = runComposeUiTest {
        var picks = 0
        val edit = ContextMenuItem("Edit") { picks++ }
        setContent {
            AniKansoPreview {
                for (layout in ListLayout.entries) {
                    CatalogueCard(
                        media = anime,
                        titleLanguage = null,
                        layout = layout,
                        contextMenu = persistentListOf(edit),
                        longPress = edit,
                    )
                }
            }
        }

        for (index in ListLayout.entries.indices) {
            onAllNodesWithText("Tomoshibi")[index].performTouchInput { longClick() }
        }
        assertEquals(2, picks)
        onNodeWithText("Edit").assertDoesNotExist()
    }

    /** Until there is something to open, a click opens the menu. */
    @Test
    fun withOnlyAMenuAClickOpensIt() = runComposeUiTest {
        var picks = 0
        val menu = persistentListOf(ContextMenuItem("Edit") { picks++ })
        setContent {
            AniKansoPreview { CatalogueCard(anime, titleLanguage = null, ListLayout.Compact, contextMenu = menu) }
        }

        onNodeWithText("Tomoshibi").performClick()
        onNodeWithText("Edit").performClick()

        assertEquals(1, picks)
    }

    @Test
    fun aClickOpensIt() = runComposeUiTest {
        var clicks = 0
        setContent {
            AniKansoPreview { CatalogueCard(anime, titleLanguage = null, ListLayout.Standard, onClick = { clicks++ }) }
        }

        onNodeWithText("Tomoshibi").assertHasClickAction().performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun withNothingToOpenTheKeyboardStillReachesIt() = runComposeUiTest {
        show(anime, ListLayout.Compact)

        onNodeWithText("Tomoshibi").assertHasNoClickAction().requestFocus().assertIsFocused()
    }

    private fun ComposeUiTest.show(media: MediaCard, layout: ListLayout) = setContent {
        AniKansoPreview { CatalogueCard(media, titleLanguage = null, layout) }
    }

    /** What the card with [title] says, a string per text. The score is left out: a screen reader hears it in words. */
    private fun ComposeUiTest.texts(title: String = "Tomoshibi"): List<String> =
        onNode(hasText(title)).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
}
