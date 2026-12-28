// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.compose.collectAsLazyPagingItems
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.feature.media.domain.MediaCharacter
import dev.vlamikx.anikanso.feature.media.domain.MediaListContext
import dev.vlamikx.anikanso.feature.media.domain.MediaListItem
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind
import dev.vlamikx.anikanso.feature.media.domain.MediaStaff
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The four whole lists, on items that Paging loads. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class) // Compose's tests, and `setMain`.
class MediaListScreenTest {

    private val events = mutableListOf<MediaListEvent>()
    private val context = MediaListContext(testMedia, TitleLanguage.ENGLISH, StaffNameLanguage.ROMAJI)

    /** The pages of the list, and those that fail when they are asked for. */
    private val pages = mutableListOf<List<MediaListItem>>()
    private val failing = mutableSetOf<Int>()
    private var neverLoads = false

    @Test
    fun aCharacterAndTheVoiceActorAreApart() = runPagedUiTest {
        pages += listOf(character(0))
        show(MediaListKind.CHARACTERS)

        onNodeWithText("Characters").assertIsDisplayed()
        // The page of a staff member doesn't exist yet.
        onNodeWithContentDescription("Voiced by Yui, Japanese").assertIsDisplayed().assertHasNoClickAction()
        onNodeWithContentDescription("Person 0, Main").performClick()

        assertEquals(listOf<MediaListEvent>(MediaListEvent.CharacterClicked(1)), events)
    }

    @Test
    fun theLanguageOfTheVoiceActorsLeadsToItsSetting() = runPagedUiTest {
        pages += listOf(character(0))
        show(MediaListKind.CHARACTERS)

        onNodeWithText("Voice actor language: Japanese · in Settings").performClick()

        assertEquals(listOf<MediaListEvent>(MediaListEvent.VoiceActorsClicked), events)
    }

    @Test
    fun nobodySpeaksInAMangaOrWorksOnAnAnimeInALanguage() {
        val manga = context.copy(media = testMedia.copy(type = MediaType.MANGA))
        for ((kind, context) in listOf(MediaListKind.CHARACTERS to manga, MediaListKind.STAFF to context)) {
            runPagedUiTest {
                pages.clear()
                pages += listOf(character(0))
                show(MediaListState(kind, context, VoiceActorLanguage.JAPANESE))

                onNodeWithText("Voice actor language", substring = true).assertDoesNotExist()
            }
        }
    }

    @Test
    fun aTitleThatIsNotKnownYetHasNoLineAboutVoiceActors() = runPagedUiTest {
        pages += listOf(character(0))
        show(MediaListState(MediaListKind.CHARACTERS, context.copy(media = null), VoiceActorLanguage.JAPANESE))

        onNodeWithText("Voice actor language", substring = true).assertDoesNotExist()
    }

    @Test
    fun someoneWithTwoRolesIsThereTwice() = runPagedUiTest {
        pages += listOf("Director", "Music").mapIndexed { position, role ->
            MediaListItem.Staff(position, MediaStaff(testPerson(PersonKind.STAFF, "Ken"), role))
        }
        show(MediaListKind.STAFF)

        for (role in listOf("Ken, Director", "Ken, Music")) onNodeWithContentDescription(role).assertIsDisplayed()
    }

    @Test
    fun aRelationSaysWhatItIsAndOpensAndIsEdited() = runPagedUiTest {
        pages += listOf(MediaListItem.Title(0, testMedia, MediaRelation.SEQUEL))
        show(MediaListState(MediaListKind.RELATIONS, context, canEdit = true))

        val poster = onNodeWithContentDescription("Sequel, Lantern, Average score: 84%")
        poster.performClick()
        poster.performTouchInput { longClick() }

        val expected = listOf(MediaListEvent.TitleClicked(7), MediaListEvent.EditEntryClicked(7))
        assertEquals<List<MediaListEvent>>(expected, events)
    }

    @Test
    fun aRecommendationHasNoRelation() = runPagedUiTest {
        pages += listOf(MediaListItem.Title(0, testMedia, relation = null))
        show(MediaListKind.RECOMMENDATIONS)

        onNodeWithText("Recommendations").assertIsDisplayed()
        onNodeWithContentDescription("Lantern, Average score: 84%").performClick()

        assertEquals(listOf<MediaListEvent>(MediaListEvent.TitleClicked(7)), events)
    }

    @Test
    fun theListsOfAHiddenTitleAreHiddenToo() = runPagedUiTest {
        pages += listOf(character(0))
        val hidden = context.copy(media = null, isHidden = true)
        show(MediaListState(MediaListKind.CHARACTERS, hidden, VoiceActorLanguage.JAPANESE))

        onNodeWithText("Adult content is hidden", substring = true).assertIsDisplayed()
        onNodeWithContentDescription("Person 0, Main").assertDoesNotExist()
    }

    @Test
    fun nothingIsDrawnBeforeTheColoursAreKnown() = runPagedUiTest {
        pages += listOf(character(0))
        show(MediaListState(MediaListKind.CHARACTERS))

        onAllNodesWithTag("media-list-screen").assertCountEquals(0)
    }

    @Test
    fun aPageThatFailsSaysSoAtTheEndAndRetries() = runPagedUiTest {
        pages += (0..<PAGE).map(::character)
        pages += listOf(character(PAGE))
        failing += 1
        show(MediaListKind.CHARACTERS)

        val list = onNode(hasScrollToIndexAction())
        list.performScrollToNode(hasText("Couldn’t load more"))
        failing.clear()
        onNodeWithText("Retry").performClick()
        waitForIdle()

        list.performScrollToNode(hasContentDescription("Person $PAGE, Main"))
        onNodeWithText("Couldn’t load more").assertDoesNotExist()
    }

    @Test
    fun aListThatCannotLoadSaysWhyAndRetries() = runPagedUiTest {
        pages += listOf(character(0))
        failing += 0
        show(MediaListKind.CHARACTERS)

        onNodeWithText("You’re offline").assertIsDisplayed()
        failing.clear()
        onNodeWithText("Retry").performClick()
        waitForIdle()

        onNodeWithContentDescription("Person 0, Main").assertIsDisplayed()
    }

    @Test
    fun aListThatHasToWaitForAniListCountsDown() = runPagedUiTest {
        pages += listOf(character(0))
        neverLoads = true
        show(MediaListKind.CHARACTERS, countdown = 42.seconds)

        onNodeWithText("42", substring = true).assertIsDisplayed()
    }

    @Test
    fun aListThatAniListHasNothingForSaysSo() = runPagedUiTest {
        pages += emptyList<MediaListItem>()
        show(MediaListKind.RECOMMENDATIONS)

        onNodeWithText("AniList has none for this title").assertIsDisplayed()
    }

    @Test
    fun pullingDownAndCtrlRRefreshTheItemsThatShow() = runPagedUiTest {
        pages += (0..<PAGE).map(::character)
        show(MediaListKind.CHARACTERS)

        onNode(hasScrollToIndexAction()).performTouchInput { swipeDown() }
        waitForIdle()
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }
        waitForIdle()

        assertEquals(List<MediaListEvent>(2) { MediaListEvent.Refresh }, events)
    }

    @Test
    fun theArrowGoesBack() = runPagedUiTest {
        pages += listOf(character(0))
        show(MediaListKind.CHARACTERS)

        onNodeWithContentDescription("Back").performClick()

        assertEquals(listOf<MediaListEvent>(MediaListEvent.BackClicked), events)
    }

    private fun character(position: Int): MediaListItem = MediaListItem.Character(
        position,
        MediaCharacter(
            testPerson(PersonKind.CHARACTER, "Person $position"),
            CharacterRole.MAIN,
            testPerson(PersonKind.STAFF, "Yui").takeIf { position == 0 },
        ),
    )

    private fun runPagedUiTest(test: suspend ComposeUiTest.() -> Unit) {
        val dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runComposeUiTest(ComposeUiTestConfig(effectContext = dispatcher), test)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun ComposeUiTest.show(kind: MediaListKind, countdown: Duration? = null) =
        show(MediaListState(kind, context, VoiceActorLanguage.JAPANESE), countdown)

    private fun ComposeUiTest.show(state: MediaListState, countdown: Duration? = null) {
        val items = Pager(PagingConfig(pageSize = PAGE)) { Items() }.flow
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                KeyboardShortcutRoot(actions = emptyMap()) {
                    CompositionLocalProvider(LocalAniListCountdown provides flowOf(countdown)) {
                        MediaListScreen(items.collectAsLazyPagingItems(), state, onEvent = { events += it })
                    }
                }
            }
        }
        waitForIdle()
    }

    private inner class Items : PagingSource<Int, MediaListItem>() {
        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, MediaListItem> {
            val page = params.key ?: 0
            if (neverLoads) awaitCancellation()
            if (page in failing) return LoadResult.Error(AppError.Network())
            return LoadResult.Page(pages[page], prevKey = null, nextKey = (page + 1).takeIf { it < pages.size })
        }

        override fun getRefreshKey(state: PagingState<Int, MediaListItem>): Int? = null
    }

    private companion object {
        /** More than fit in the window. */
        const val PAGE = 40
    }
}
