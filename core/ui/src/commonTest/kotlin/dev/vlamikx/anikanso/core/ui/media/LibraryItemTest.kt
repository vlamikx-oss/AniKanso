// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.ContextMenuItem
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** What the Standard and the Compact item say and do, to the eye, a finger, a mouse and a screen reader. */
@OptIn(ExperimentalTestApi::class)
class LibraryItemTest {

    @Test
    fun aScreenReaderHearsEveryValueOfAStandardItemInWords() = runComposeUiTest {
        setContent { Standard(airing) }

        val hints = listOf("Episode 10 airs in 2d 4h", "Episode 7 of 12", "Your score: 8.5")
        assertEquals(hints, spokenHints())
        assertEquals(listOf(TITLE, "TV", "2 new"), spokenTexts())
        onNodeWithContentDescription("Watched episode 8").assertIsEnabled()
    }

    @Test
    fun aCompactItemLeavesOutTheFormatAndTheCountdown() = runComposeUiTest {
        setContent { Compact(airing) }

        assertEquals(listOf("Episode 7 of 12", "Your score: 8.5"), spokenHints())
        assertEquals(listOf(TITLE, "2 new"), spokenTexts())
        onNodeWithContentDescription("Watched episode 8").assertIsEnabled()
    }

    @Test
    fun aBlockItemLeavesOutTheFormatAndTheScore() = runComposeUiTest {
        setContent { Block(airing) }

        assertEquals(listOf("Episode 7 of 12", "Episode 10 airs in 2d 4h"), spokenHints())
        assertEquals(listOf(TITLE, "2 new"), spokenTexts())
        onNodeWithContentDescription("Watched episode 8").assertIsEnabled()
    }

    @Test
    fun aMangaIsReadInChapters() = runComposeUiTest {
        setContent { Compact(manga.copy(status = MediaListStatus.REPEATING)) }

        assertEquals(listOf("Chapter 34 of 120", "Rereading"), spokenHints())
        onNodeWithContentDescription("Read chapter 35").assertIsEnabled()
    }

    @Test
    fun anUnknownTotalIsLeftOut() = runComposeUiTest {
        setContent { Compact(manga.copy(media = manga.media.copy(chapters = null))) }

        assertEquals(listOf("Chapter 34"), spokenHints())
        onNodeWithContentDescription("Read chapter 35").assertIsEnabled()
    }

    @Test
    fun atTheAiredCountAnAnimeIsCaughtUpAndCountsNoFurther() = runComposeUiTest {
        setContent { Compact(airing.copy(progress = 9)) }

        assertEquals(listOf("Episode 9 of 12", "Your score: 8.5", "Caught up"), spokenHints())
        assertEquals(listOf(TITLE), spokenTexts())
        onNodeWithContentDescription("Watched episode 10").assertIsNotEnabled()
    }

    @Test
    fun atTheTotalAMangaIsCaughtUpAndCountsNoFurther() = runComposeUiTest {
        setContent { Compact(manga.copy(progress = 120)) }

        assertEquals(listOf("Chapter 120 of 120", "Caught up"), spokenHints())
        onNodeWithContentDescription("Read chapter 121").assertIsNotEnabled()
    }

    @Test
    fun onlyAnEntryInProgressHasAPlusOneNewEpisodesAndCaughtUp() {
        for (status in MediaListStatus.entries) {
            val inProgress = status == MediaListStatus.CURRENT || status == MediaListStatus.REPEATING
            assertEquals(inProgress, airing.copy(status = status).canAdvance, "$status")
            assertEquals(if (inProgress) 2 else 0, airing.copy(status = status).newEpisodes, "$status")
            assertEquals(inProgress, airing.copy(status = status, progress = 9).isCaughtUp, "$status")
        }
    }

    @Test
    fun aCompletedEntryHasNoPlusOneButton() = runComposeUiTest {
        setContent { Standard(airing.copy(status = MediaListStatus.COMPLETED)) }

        assertEquals(0, onAllNodes(hasText("+1"), useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(1, onAllNodes(isClickable).fetchSemanticsNodes().size)
    }

    @Test
    fun aRowNamesItsStatusOnlyWhereItsListDoesNot() {
        val anime = mapOf(
            MediaListStatus.CURRENT to "Watching",
            MediaListStatus.REPEATING to "Rewatching",
            MediaListStatus.PLANNING to "Planning",
            MediaListStatus.COMPLETED to "Completed",
            MediaListStatus.PAUSED to "Paused",
            MediaListStatus.DROPPED to "Dropped",
        )
        for ((status, word) in anime) {
            val item = airing.copy(status = status, scoreRaw = 0)
            val shownAnyway = listOf(word).filter { status == MediaListStatus.REPEATING }
            runComposeUiTest {
                setContent { Compact(item) }
                assertEquals(listOf("Episode 7 of 12") + shownAnyway, spokenHints())
            }
            runComposeUiTest {
                setContent { Compact(item.copy(showStatus = true)) }
                assertEquals(listOf("Episode 7 of 12", word), spokenHints())
            }
        }
    }

    @Test
    fun theScoreIsReadInTheScoreFormat() {
        val cases = listOf(
            Triple(ScoreFormat.POINT_100, 85, "Your score: 85"),
            Triple(ScoreFormat.POINT_10_DECIMAL, 85, "Your score: 8.5"),
            Triple(ScoreFormat.POINT_10_DECIMAL, 80, "Your score: 8"),
            Triple(ScoreFormat.POINT_10, 85, "Your score: 8"),
            Triple(ScoreFormat.POINT_10, 5, "Your score: 0"),
            Triple(ScoreFormat.POINT_5, 60, "Your score: 3 of 5 stars"),
            Triple(ScoreFormat.POINT_3, 30, "Your score: Disliked"),
            Triple(ScoreFormat.POINT_3, 50, "Your score: Average"),
            Triple(ScoreFormat.POINT_3, 85, "Your score: Liked"),
        )
        for ((format, raw, hint) in cases) {
            runComposeUiTest {
                setContent { AniKansoPreview { ScoreDisplay(raw, format) } }
                onNodeWithContentDescription(hint).assertExists("$raw in $format")
            }
        }
    }

    @Test
    fun anUnscoredEntryShowsNoScore() {
        for (format in ScoreFormat.entries) {
            runComposeUiTest {
                setContent { AniKansoPreview { ScoreDisplay(raw = 0, format) } }
                assertEquals(0, onNode(isRoot()).fetchSemanticsNode().children.size, "$format")
            }
        }
    }

    @Test
    fun theCountdownIsAsShortAsItGets() {
        val cases = listOf(
            14.days + 23.hours + 59.minutes to "14d 23h",
            5.days to "5d 0h",
            3.hours + 20.minutes to "3h 20m",
            47.minutes + 30.seconds to "47m",
            20.seconds to "1m",
        )
        for ((left, text) in cases) {
            runComposeUiTest {
                setContent { Standard(airing.copy(nextEpisode = AiringEpisode(10, Now + left))) }
                assertEquals("Episode 10 airs in $text", spokenHints().first())
            }
        }
    }

    @Test
    fun anEpisodeThatHasJustAiredHasNoCountdown() = runComposeUiTest {
        setContent { Standard(airing.copy(nextEpisode = AiringEpisode(10, Now + Duration.ZERO))) }

        assertEquals(listOf("Episode 7 of 12", "Your score: 8.5"), spokenHints())
    }

    @Test
    fun hoveringAValueShowsItsHint() = runComposeUiTest {
        setContent { Standard(airing) }

        hinted("Episode 7 of 12").performMouseInput { moveTo(center) }

        waitUntilExactlyOneExists(hasText("Episode 7 of 12"))
    }

    @Test
    fun plusOneCountsAndLeavesTheRowAlone() = eachLayout { layout ->
        val picked = mutableListOf<String>()
        setContent { layout(airing) { picked += it } }

        onNodeWithContentDescription("Watched episode 8").performClick()

        assertEquals(listOf(PLUS_ONE), picked)
    }

    @Test
    fun aTapOnADisabledPlusOneDoesNotOpenTheRow() = eachLayout { layout ->
        val picked = mutableListOf<String>()
        setContent { layout(airing.copy(progress = 9)) { picked += it } }

        hinted("Watched episode 10").performTouchInput { click() }
        waitForIdle()

        assertEquals(emptyList(), picked)
    }

    @Test
    fun aLongPressOnAHintShowsItAndNotTheMenu() {
        for (hint in listOf("Episode 7 of 12", "Watched episode 8")) {
            eachLayout { layout ->
                val picked = mutableListOf<String>()
                setContent { layout(airing) { picked += it } }

                longPress(hinted(hint))

                assertEquals(listOf(true, false), listOf(isShown(hint), isShown(MENU)), hint)
                assertEquals(emptyList(), picked, hint)
            }
        }
    }

    @Test
    fun aLongPressOnADisabledPlusOneShowsItsHintAndNotTheMenu() = eachLayout { layout ->
        setContent { layout(airing.copy(progress = 9)) {} }

        longPress(hinted("Watched episode 10"))

        assertEquals(listOf(true, false), listOf(isShown("Watched episode 10"), isShown(MENU)))
    }

    @Test
    fun aLongPressElsewhereOpensTheMenu() = eachLayout { layout ->
        setContent { layout(airing) {} }

        longPress(onNodeWithText(TITLE, useUnmergedTree = true))

        assertTrue(isShown(MENU))
    }

    @Test
    fun aScreenReaderGetsTheMenuBesideTheHints() = eachLayout { layout ->
        val picked = mutableListOf<String>()
        setContent { layout(airing) { picked += it } }

        val row = onNodeWithText(TITLE).fetchSemanticsNode()
        assertTrue("Episode 7 of 12" in row.hints)
        assertTrue(row.config[SemanticsActions.CustomActions].single { it.label == MENU }.action())

        assertEquals(listOf(MENU), picked)
    }
}

private const val TITLE = "Frieren"
private const val MENU = "Edit entry"
private const val PLUS_ONE = "+1"
private const val ROW = "the row"
private val Now = Instant.parse("2026-01-15T18:00:00Z")

private val airing = LibraryItem(
    media = media(MediaType.ANIME, MediaFormat.TV, MediaStatus.RELEASING).copy(episodes = 12),
    status = MediaListStatus.CURRENT,
    progress = 7,
    scoreRaw = 85,
    scoreFormat = ScoreFormat.POINT_10_DECIMAL,
    titleLanguage = null,
    airedEpisodes = 9,
    nextEpisode = AiringEpisode(10, Now + 2.days + 4.hours),
)

private val manga = LibraryItem(
    media = media(MediaType.MANGA, MediaFormat.MANGA, MediaStatus.RELEASING).copy(chapters = 120),
    status = MediaListStatus.CURRENT,
    progress = 34,
    scoreRaw = 0,
    scoreFormat = ScoreFormat.POINT_100,
    titleLanguage = null,
)

private fun media(type: MediaType, format: MediaFormat, status: MediaStatus) = MediaCard(
    id = 1,
    type = type,
    format = format,
    status = status,
    isAdult = false,
    title = MediaTitle(romaji = TITLE, english = null, native = null),
    cover = MediaCover(medium = null, large = null, extraLarge = null, color = null),
    episodes = null,
    chapters = null,
    volumes = null,
    startYear = null,
    weightedScore = null,
    genres = emptyList(),
    nextAiringEpisode = null,
)

/** A row that reports what is picked on it: itself, its +1 or its menu item. */
private typealias Layout = @Composable (LibraryItem, (String) -> Unit) -> Unit

@Composable
private fun Standard(item: LibraryItem, onPick: (String) -> Unit = {}) = AniKansoPreview {
    StandardItem(
        item = item,
        now = Now,
        onClick = { onPick(ROW) },
        modifier = Modifier.width(400.dp),
        onPlusOne = { onPick(PLUS_ONE) },
        contextMenu = persistentListOf(ContextMenuItem(MENU) { onPick(MENU) }),
    )
}

@Composable
private fun Compact(item: LibraryItem, onPick: (String) -> Unit = {}) = AniKansoPreview {
    CompactItem(
        item = item,
        onClick = { onPick(ROW) },
        modifier = Modifier.width(400.dp),
        onPlusOne = { onPick(PLUS_ONE) },
        contextMenu = persistentListOf(ContextMenuItem(MENU) { onPick(MENU) }),
    )
}

@Composable
private fun Block(item: LibraryItem, layout: ListLayout = ListLayout.Standard, onPick: (String) -> Unit = {}) =
    AniKansoPreview {
        BlockItem(
            item = item,
            now = Now,
            layout = layout,
            onClick = { onPick(ROW) },
            onPlusOne = { onPick(PLUS_ONE) },
            modifier = Modifier.width(400.dp),
            contextMenu = persistentListOf(ContextMenuItem(MENU) { onPick(MENU) }),
        )
    }

@OptIn(ExperimentalTestApi::class)
private fun eachLayout(test: ComposeUiTest.(Layout) -> Unit) {
    val layouts = listOf<Layout>(
        { item, onPick -> Standard(item, onPick) },
        { item, onPick -> Compact(item, onPick) },
        { item, onPick -> Block(item, ListLayout.Standard, onPick) },
        { item, onPick -> Block(item, ListLayout.Compact, onPick) },
    )
    layouts.forEach { layout -> runComposeUiTest { test(layout) } }
}

private val isClickable = hasClickAction()

private val SemanticsNode.hints: List<String>
    get() = config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }.orEmpty()

/** The hints a screen reader reads on the row, without the +1, which is a stop of its own. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.spokenHints(): List<String> = onNodeWithText(TITLE).fetchSemanticsNode().hints

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.spokenTexts(): List<String> =
    onNodeWithText(TITLE).fetchSemanticsNode().config[SemanticsProperties.Text].map { it.text }

/** What [hint] names, wherever its semantics are merged into. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.hinted(hint: String): SemanticsNodeInteraction =
    onNodeWithContentDescription(hint, useUnmergedTree = true)

/** Long-presses [node], and moves the clock on only as far as a tooltip or a menu needs to open. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.longPress(node: SemanticsNodeInteraction) {
    waitForIdle()
    mainClock.autoAdvance = false
    node.performTouchInput { longClick() }
    mainClock.advanceTimeBy(POPUP_OPENS_MILLIS)
}

private const val POPUP_OPENS_MILLIS = 300L

/** Whether [text] is on the screen as a text, as a tooltip or a menu item is, rather than only as a label. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.isShown(text: String): Boolean =
    onAllNodes(hasText(text)).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
