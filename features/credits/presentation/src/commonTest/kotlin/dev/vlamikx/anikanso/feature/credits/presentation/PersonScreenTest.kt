// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTopPositionInRootIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.compose.collectAsLazyPagingItems
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonDate
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.feature.credits.domain.PersonInfo
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia.Part
import dev.vlamikx.anikanso.feature.credits.domain.YearsActive
import dev.vlamikx.anikanso.feature.profile.api.Heart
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

/** The page of a character, a staff member and a studio, with lists that Paging loads. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class) // Compose's tests, and `setMain`.
class PersonScreenTest {

    private val events = mutableListOf<PersonEvent>()

    /** What shows. A tab that is picked opens. */
    private var state by mutableStateOf(testPage)

    /** Not while another page covers it. */
    private var isThere by mutableStateOf(true)

    /** The pages of titles, and those that fail when they are asked for. */
    private var pages = listOf(List(PAGE) { testTitle(it) })
    private val failing = mutableSetOf<Int>()
    private var neverLoads = false

    @Test
    fun theHeaderHasTheNamesAndTheFavouritesInWords() = runPagedUiTest {
        show()

        for (text in listOf("Mia Vale", "ミア", "Mimi, Miss Vale", "23k favourites")) {
            onNodeWithText(text).assertIsDisplayed()
        }
    }

    @Test
    fun aViewersHeartSaysTheFavouritesToo() = runPagedUiTest {
        state = state.copy(favourite = Heart(isFavourite = true, canToggle = true))
        show()

        onNodeWithText("23k favourites").assertDoesNotExist()
        onNodeWithContentDescription("Favourite\u00A0· 23k favourites").assertIsOn().performClick()

        assertEquals(listOf<PersonEvent>(PersonEvent.HeartClicked), events)
    }

    @Test
    fun aHeartIsDisabledWhenAniListBlocksIt() = runPagedUiTest {
        val heart = Heart(isFavourite = false, canToggle = true)
        state = state.copy(favourite = heart, info = testInfo.copy(isFavouriteBlocked = true))
        show()

        onNodeWithContentDescription("Can’t be a favourite\u00A0· 23k favourites").assertIsNotEnabled()
    }

    @Test
    fun aStudiosHeartIsBesideItsNameAndFavourites() = runPagedUiTest {
        state = PersonState(
            kind = PersonKind.STUDIO,
            isRead = true,
            person = PersonCard(PersonKind.STUDIO, id = 1, name = PersonName(full = "Studio Pier")),
            info = PersonInfo(favourites = 20_194),
            favourite = Heart(isFavourite = false, canToggle = true),
        )
        show()

        onNodeWithText("20k favourites").assertIsDisplayed()
        onNodeWithContentDescription("Favourite").assertIsOff().performClick()

        assertEquals(listOf<PersonEvent>(PersonEvent.HeartClicked), events)
    }

    @Test
    fun belowAJapaneseNameIsTheOneInLatinLetters() = runPagedUiTest {
        state = state.copy(nameLanguage = StaffNameLanguage.NATIVE)
        show()

        onNodeWithText("Mia Vale").assertIsDisplayed()
        onNodeWithText("ミア").performClick()

        assertEquals(listOf<PersonEvent>(PersonEvent.OpenOnAniListClicked), events)
    }

    @Test
    fun aNameThatIsASpoilerWaitsForATap() = runPagedUiTest {
        show()
        onNodeWithText("The Moon").assertDoesNotExist()

        onNodeWithContentDescription("Other names, a spoiler").performClick()
        assertEquals(listOf<PersonEvent>(PersonEvent.SpoilerNamesClicked), events)

        state = state.copy(unfolded = Unfolded(spoilerNames = true))
        waitForIdle()
        onNodeWithText("The Moon").assertIsDisplayed()
        onNodeWithContentDescription("Other names, a spoiler").assertDoesNotExist()
    }

    @Test
    fun theInfoIsRowsInOrderWithoutTheEmptyOnes() = runPagedUiTest {
        state = state.copy(info = testInfo.copy(age = null))
        show()

        val rows = listOf("Birthday" to "Jun 26", "Gender" to "Female", "Blood type" to "B")
        for ((label, value) in rows) {
            onNodeWithText(label).assertIsDisplayed()
            onNodeWithText(value).assertIsDisplayed()
        }
        val tops = rows.map { (label, _) -> onNodeWithText(label).getUnclippedBoundsInRoot().top }
        assertEquals(tops.sorted(), tops)
        onNodeWithText("Age").assertDoesNotExist()
        onNodeWithText("She keeps", substring = true).assertExists()
    }

    @Test
    fun aCharacterThatNothingIsKnownOfSaysSo() = runPagedUiTest {
        state = state.copy(info = PersonInfo())
        show()

        onNodeWithText("AniList says nothing more about this character").assertIsDisplayed()
    }

    @Test
    fun theTitlesHaveTheRoleAndTheVoiceActorAndOpenAndAreEdited() = runPagedUiTest {
        state = state.copy(pickedTab = PersonTab.Media, canEdit = true)
        show()

        onNodeWithTag(TestTags.MEDIA_TAB).assertIsSelected()
        val poster = onNodeWithContentDescription("Main, Title 0")
        poster.performClick()
        poster.performTouchInput { longClick() }
        onAllNodesWithContentDescription("Voiced by Yui").onFirst().performClick()

        val expected = listOf(
            PersonEvent.TitleClicked(100),
            PersonEvent.EditEntryClicked(100),
            PersonEvent.PersonClicked(PersonKind.STAFF, 9),
        )
        assertEquals(expected, events)
    }

    @Test
    fun aStaffMembersInfoIsRowsInOrder() = runPagedUiTest {
        val info = testInfo.copy(
            dateOfDeath = PersonDate(year = 2025),
            yearsActive = YearsActive(2003),
            homeTown = "Sanmu",
            occupations = listOf("Voice Actor", "Vocalist"),
        )
        state = PersonState(PersonKind.STAFF, isRead = true, person = testStaff, info = info)
        show()

        val rows = listOf(
            "Birthday" to "Jun 26",
            "Date of death" to "2025",
            "Age" to "17-19",
            "Gender" to "Female",
            "Blood type" to "B",
            "Years active" to "2003–",
            "Home town" to "Sanmu",
            "Occupations" to "Voice Actor, Vocalist",
        )
        rows.forEach { (_, value) -> onNodeWithText(value).assertExists() }
        val tops = rows.map { (label, _) -> onNodeWithText(label).fetchSemanticsNode().positionInRoot.y }
        assertEquals(tops.sorted(), tops)

        for ((years, text) in mapOf(YearsActive(2003, 2010) to "2003–2010", YearsActive(2003, 2003) to "2003")) {
            state = state.copy(info = info.copy(yearsActive = years))
            waitForIdle()
            onNodeWithText(text).assertExists()
        }
    }

    @Test
    fun aStaffMemberHasCharactersWhoOpen() = runPagedUiTest {
        state = PersonState(PersonKind.STAFF, isRead = true, person = testStaff, info = testInfo)
        show()
        onNodeWithTag(TestTags.CHARACTERS_TAB).assertDoesNotExist()

        state = state.copy(hasCharacters = true, titleLanguage = TitleLanguage.ENGLISH)
        waitForIdle()
        onNodeWithTag(TestTags.CHARACTERS_TAB).performClick()
        waitForIdle()
        onNodeWithContentDescription("Role 0, English 0").performClick()

        assertEquals(listOf<PersonEvent>(PersonEvent.PersonClicked(PersonKind.CHARACTER, 200)), events)
    }

    @Test
    fun everythingAStaffMemberDidOnATitleIsAboveIt() = runPagedUiTest {
        pages = listOf(listOf(testTitle(0).copy(part = Part.Staff(listOf("Director", "Script")))))
        state = PersonState(PersonKind.STAFF, isRead = true, person = testStaff, pickedTab = PersonTab.Media)
        show()

        onNodeWithContentDescription("Director, Script, Title 0").assertIsDisplayed()
    }

    @Test
    fun aStudioIsItsNameOverItsTitles() = runPagedUiTest {
        val title = testTitle(0).let { it.copy(media = it.media.copy(format = MediaFormat.TV), part = Part.Studio) }
        pages = listOf(listOf(title))
        val studio = PersonCard(PersonKind.STUDIO, 7, PersonName(full = "Studio Pier"))
        state = PersonState(PersonKind.STUDIO, isRead = true, person = studio, info = PersonInfo(favourites = 20_194))
        show()

        onNodeWithText("20k favourites").assertIsDisplayed()
        onNodeWithTag(TestTags.INFO_TAB).assertDoesNotExist()
        onNodeWithTag(TestTags.MEDIA_TAB).assertDoesNotExist()
        onNodeWithContentDescription("TV, Title 0").performClick()
        onNodeWithText("Studio Pier").performClick()

        assertEquals(listOf(PersonEvent.TitleClicked(100), PersonEvent.OpenOnAniListClicked), events)
    }

    @Test
    fun aPageThatFailsSaysSoAtTheEndAndRetries() = runPagedUiTest {
        pages = pages + listOf(listOf(testTitle(PAGE)))
        failing += 1
        state = state.copy(pickedTab = PersonTab.Media)
        show()

        val page = onNode(hasScrollToIndexAction())
        page.performScrollToNode(hasText("Couldn’t load more"))
        failing.clear()
        onNodeWithText("Retry").performClick()
        waitForIdle()

        page.performScrollToNode(hasContentDescription("Title $PAGE", substring = true))
        onNodeWithText("Couldn’t load more").assertDoesNotExist()
    }

    @Test
    fun withoutTheFirstTitlesTheirTabSaysWhy() = runPagedUiTest {
        neverLoads = true
        state = state.copy(pickedTab = PersonTab.Media, missing = Missing.Failed(LoadFailure.Offline))
        show()

        onNodeWithText("You’re offline").assertIsDisplayed()
        onNodeWithText("Retry").performClick()

        assertEquals(listOf<PersonEvent>(PersonEvent.Retry), events)
    }

    @Test
    fun withNothingStoredThePageSaysWhy() = runPagedUiTest {
        state = PersonState(PersonKind.CHARACTER, isRead = true, missing = Missing.Failed(LoadFailure.Offline))
        show()

        onNodeWithText("You’re offline").assertIsDisplayed()
        onNodeWithTag(TestTags.INFO_TAB).assertDoesNotExist()

        state = state.copy(missing = Missing.NotFound)
        waitForIdle()
        onNodeWithText("Couldn’t find this on AniList").assertIsDisplayed()
        onNodeWithText("Retry").assertDoesNotExist()
    }

    @Test
    fun aPageThatHasToWaitForAniListCountsDown() = runPagedUiTest {
        state = PersonState(PersonKind.CHARACTER, isRead = true)
        show(countdown = 42.seconds)

        onNodeWithText("42", substring = true).assertIsDisplayed()
    }

    @Test
    fun theTabsStayAtTheTopAndEachKeepsItsPlace() = runPagedUiTest {
        state = state.copy(pickedTab = PersonTab.Media, info = testInfo.copy(description = "Long. ".repeat(2_000)))
        show()
        val page = onNode(hasScrollToIndexAction())
        page.performScrollToNode(hasContentDescription("Title 30", substring = true))
        waitForIdle()
        val top = onNodeWithTag(TestTags.MEDIA_TAB).getUnclippedBoundsInRoot().top

        // The Info starts below the tabs, and not somewhere in the middle.
        onNodeWithTag(TestTags.INFO_TAB).performClick()
        waitForIdle()
        onNodeWithTag(TestTags.INFO_TAB).assertTopPositionInRootIsEqualTo(top)
        onNodeWithText("Birthday").assertIsDisplayed()

        onNodeWithTag(TestTags.MEDIA_TAB).performClick()
        waitForIdle()
        onNodeWithContentDescription("Title 30", substring = true).assertIsDisplayed()
    }

    @Test
    fun thePlaceOfEachTabIsKeptWhileThePageIsAway() = runPagedUiTest {
        state = state.copy(pickedTab = PersonTab.Media)
        show()
        onNode(hasScrollToIndexAction()).performScrollToNode(hasContentDescription("Title 30", substring = true))
        waitForIdle()
        onNodeWithTag(TestTags.INFO_TAB).performClick()
        waitForIdle()

        isThere = false
        waitForIdle()
        isThere = true
        waitForIdle()
        onNodeWithTag(TestTags.MEDIA_TAB).performClick()
        waitForIdle()

        onNodeWithContentDescription("Title 30", substring = true).assertIsDisplayed()
    }

    @Test
    fun aTabThatStaysAtTheTopDoesNotScrollThePageWhenItIsClicked() = runPagedUiTest {
        state = state.copy(pickedTab = PersonTab.Media)
        show()
        onNode(hasScrollToIndexAction()).performScrollToNode(hasContentDescription("Title 30", substring = true))
        waitForIdle()
        val title = onNodeWithContentDescription("Title 30", substring = true)
        val top = title.getUnclippedBoundsInRoot().top

        onNodeWithTag(TestTags.MEDIA_TAB).performClick()
        waitForIdle()

        title.assertTopPositionInRootIsEqualTo(top)
    }

    @Test
    fun aShortTabDoesNotLoseThePlaceOfTheOtherOne() = runPagedUiTest {
        state = state.copy(pickedTab = PersonTab.Media)
        show()
        onNode(hasScrollToIndexAction()).performScrollToNode(hasContentDescription("Title 30", substring = true))
        waitForIdle()

        // It is too short to scroll the header away.
        onNodeWithTag(TestTags.INFO_TAB).performClick()
        waitForIdle()
        onNodeWithText("Mimi, Miss Vale").assertIsDisplayed()

        onNodeWithTag(TestTags.MEDIA_TAB).performClick()
        waitForIdle()
        onNodeWithContentDescription("Title 30", substring = true).assertIsDisplayed()
    }

    @Test
    fun ctrlAndRRefreshes() = runPagedUiTest {
        show()

        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }

        assertEquals(listOf<PersonEvent>(PersonEvent.Refresh), events)
    }

    /** Runs Paging on the test's own thread. */
    private fun runPagedUiTest(test: suspend ComposeUiTest.() -> Unit) {
        val dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runComposeUiTest(ComposeUiTestConfig(effectContext = dispatcher), test)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun ComposeUiTest.show(countdown: Duration? = null) {
        val items = Pager(PagingConfig(pageSize = PAGE)) { Titles() }.flow
        val characters = flowOf(PagingData.from(List(3) { testPlayed(it) }))
        setContent {
            val places = rememberSaveableStateHolder()
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                KeyboardShortcutRoot(actions = emptyMap()) {
                    CompositionLocalProvider(LocalAniListCountdown provides flowOf(countdown)) {
                        if (isThere) {
                            places.SaveableStateProvider("page") {
                                PersonScreen(
                                    lists = PersonLists(
                                        items.collectAsLazyPagingItems(),
                                        characters.collectAsLazyPagingItems(),
                                    ),
                                    state = state,
                                    onEvent = {
                                        when (it) {
                                            is PersonEvent.TabPicked -> state = state.copy(pickedTab = it.tab)
                                            else -> events += it
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
        waitForIdle()
    }

    private inner class Titles : PagingSource<Int, PersonMedia>() {
        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, PersonMedia> {
            val page = params.key ?: 0
            if (neverLoads) awaitCancellation()
            if (page in failing) return LoadResult.Error(AppError.Network())
            return LoadResult.Page(pages[page], prevKey = null, nextKey = (page + 1).takeIf { it < pages.size })
        }

        override fun getRefreshKey(state: PagingState<Int, PersonMedia>): Int? = null
    }

    private companion object {
        /** More than fit in the window. */
        const val PAGE = 40

        val testPage =
            PersonState(PersonKind.CHARACTER, isRead = true, person = testCharacter, info = testInfo)
    }
}
