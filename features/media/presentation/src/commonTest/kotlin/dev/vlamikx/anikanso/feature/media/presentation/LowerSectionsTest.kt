// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.TestTimeZone
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind
import dev.vlamikx.anikanso.feature.media.domain.SectionStart
import kotlinx.coroutines.flow.flowOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The characters, the staff, the relations, the stats and the Recommendations. */
@OptIn(ExperimentalTestApi::class)
class LowerSectionsTest {

    private val events = mutableListOf<MediaEvent>()

    @Test
    fun everyoneSaysWhoTheyAre() = runComposeUiTest {
        show(LowerContent(testSections))

        for (title in Titles) onNode(hasText(title) and isHeading()).assertExists()
        for (person in listOf("Mia, Main", "Voiced by Yui", "Tom, Supporting", "Ken, Director", "Ken, Music")) {
            onNodeWithContentDescription(person).assertExists()
        }
    }

    @Test
    fun aCharacterTheirVoiceActorAndAStaffMemberOpen() = runComposeUiTest {
        show(LowerContent(testSections))

        val people = testSections.characters?.items.orEmpty().first().run { listOf(character, voiceActor) } +
            testSections.staff?.items.orEmpty().first().person
        for (name in listOf("Mia, Main", "Voiced by Yui", "Ken, Director")) {
            // The focus scrolls the page to them, and not only their row.
            val person = onNodeWithContentDescription(name).requestFocus()
            waitForIdle()
            person.performClick()
        }

        val clicks = people.map { MediaEvent.PersonClicked(checkNotNull(it).kind, it.id) }
        assertEquals<List<MediaEvent>>(clicks, events.filterIsInstance<MediaEvent.PersonClicked>())
    }

    @Test
    fun aRelationOpens() = runComposeUiTest {
        show(LowerContent(testSections))

        // The focus scrolls the page to it, and not only its row.
        onNodeWithContentDescription("Sequel, Lantern 2, Average score: 84%").requestFocus().performClick()

        assertEquals(MediaEvent.TitleClicked(8), events.last())
    }

    @Test
    fun aRecommendationOpensAndSaysNoRelation() = runComposeUiTest {
        show(LowerContent(testSections))

        onNodeWithContentDescription("Night, Average score: 84%").requestFocus().performClick()

        assertEquals(MediaEvent.TitleClicked(9), events.last())
    }

    @Test
    fun onlyAListWithMoreHasAButtonToAllOfIt() = runComposeUiTest {
        show(LowerContent(testSections.copy(staff = testSections.staff?.copy(hasMore = true))))

        onAllNodesWithContentDescription("See all", substring = true).assertCountEquals(1)
        onNodeWithContentDescription("See all: Staff").performScrollTo().performClick()

        assertEquals(MediaEvent.SeeAllClicked(MediaListKind.STAFF), events.last())
    }

    @Test
    fun aLongPressOnATitleEditsItsEntryForAViewer() = runComposeUiTest {
        show(LowerContent(testSections), canEdit = true)

        for (title in listOf("Sequel, Lantern 2, Average score: 84%", "Night, Average score: 84%")) {
            onNodeWithContentDescription(title).requestFocus().performTouchInput { longClick() }
        }

        assertEquals(
            listOf<MediaEvent>(MediaEvent.EditEntryClicked(8), MediaEvent.EditEntryClicked(9)),
            events.takeLast(2),
        )
    }

    @Test
    fun aGuestHasNothingToEdit() = runComposeUiTest {
        show(LowerContent(testSections))
        events.clear()

        onNodeWithContentDescription("Night, Average score: 84%").requestFocus().performMouseInput { rightClick() }

        onNodeWithText("Edit entry").assertDoesNotExist()
        assertEquals(emptyList(), events)
    }

    @Test
    fun theKeyboardWalksAlongARowAndOpensARelation() = runComposeUiTest {
        show(LowerContent(testSections))

        onNodeWithContentDescription("Ken, Music").requestFocus()
        for (key in listOf(Key.Tab, Key.Enter)) onAllNodes(isRoot()).onLast().performKeyInput { pressKey(key) }

        assertEquals(MediaEvent.TitleClicked(8), events.last())
    }

    @Test
    fun aSectionWithNothingInItIsHidden() = runComposeUiTest {
        show(
            LowerContent(
                testSections.copy(characters = SectionStart(emptyList()), relations = SectionStart(emptyList())),
            ),
        )

        onNodeWithText("Staff").assertExists()
        onNodeWithText("Characters").assertDoesNotExist()
        onNodeWithText("Relations").assertDoesNotExist()
    }

    @Test
    fun whatIsStillToComeHasPlaceholders() = runComposeUiTest {
        show(LowerContent(testSections.copy(characters = null)))

        for (title in Titles) onNodeWithText(title).assertExists()
        onAllNodes(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertCountEquals(1)
        onNodeWithContentDescription("Ken, Music").assertExists()
    }

    @Test
    fun aFailureIsSaidOnceWithARetry() = runComposeUiTest {
        show(LowerContent(failure = LoadFailure.Offline))

        for (title in Titles) onNodeWithText(title).assertDoesNotExist()
        onNodeWithText("You’re offline").assertExists()
        onNodeWithText("Retry").performScrollTo().performClick()

        assertEquals(MediaEvent.LowerSectionsRetry, events.last())
    }

    @Test
    fun aFailureLeavesTheSectionsThatAreStored() = runComposeUiTest {
        show(LowerContent(testSections.copy(characters = null), LoadFailure.NotAnswering))

        onNodeWithText("AniList isn’t answering").assertExists()
        onNodeWithText("Characters").assertDoesNotExist()
        onNodeWithText("Staff").assertExists()
    }

    @Test
    fun whileAniListAsksToWaitTheTimeCountsDown() = runComposeUiTest {
        show(LowerContent(), wait = 42.seconds)

        onNodeWithText("0:42", substring = true).assertExists()
        onNodeWithText("Characters").assertDoesNotExist()
    }

    @Test
    fun theyAreAskedForOnceTheyAreAScreenAway() = runComposeUiTest {
        // The hero alone is taller than two of these windows.
        show(LowerContent(), height = 120.dp)
        waitForIdle()
        assertEquals(emptyList(), events)

        repeat(3) { onNodeWithTag("media-screen").performTouchInput { swipeUp() } }
        waitForIdle()

        assertEquals(listOf<MediaEvent>(MediaEvent.LowerSectionsNear), events)
    }

    @Test
    fun aPageThatEndsOnTheScreenAsksAtOnce() = runComposeUiTest {
        show(LowerContent())
        waitForIdle()

        assertEquals(listOf<MediaEvent>(MediaEvent.LowerSectionsNear), events)
        onAllNodesWithContentDescription("Ken, Music").assertCountEquals(0)
    }

    private fun ComposeUiTest.show(
        lower: LowerContent,
        height: Dp? = null,
        wait: Duration? = null,
        canEdit: Boolean = false,
    ) = setContent {
        val page = MediaState.Page(
            media = testMedia,
            titleLanguage = TitleLanguage.ENGLISH,
            top = TopContent.Loaded(testTop),
            now = TestStart,
            timeZone = TestTimeZone,
            lower = lower,
            canEdit = canEdit,
        )
        CompositionLocalProvider(LocalAniListCountdown provides flowOf(wait)) {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                KeyboardShortcutRoot(actions = emptyMap()) {
                    Box(if (height == null) Modifier else Modifier.requiredHeight(height)) {
                        MediaScreen(page, onEvent = { events += it })
                    }
                }
            }
        }
    }
}

private val Titles = listOf("Characters", "Staff", "Relations", "Stats", "Recommendations")
