// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaSource
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PartialDate
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.TestTimeZone
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.feature.media.domain.MediaLink
import dev.vlamikx.anikanso.feature.media.domain.MediaStudio
import dev.vlamikx.anikanso.feature.media.domain.MediaTag
import dev.vlamikx.anikanso.feature.media.domain.MediaTop
import dev.vlamikx.anikanso.feature.media.domain.Trailer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** The synopsis, the Info card and the Links card, which show what the ViewModel makes of the events. */
@OptIn(ExperimentalTestApi::class)
class SectionsTest {

    private val events = mutableListOf<MediaEvent>()
    private var unfolded by mutableStateOf(Unfolded())

    @Test
    fun theArrowUnfoldsALongSynopsisAndFoldsItAgain() = runComposeUiTest {
        show(testTop.copy(description = List(9) { "Line $it" }.joinToString("<br>")))

        onNodeWithContentDescription("Show the whole synopsis").performScrollTo().performClick()
        onNodeWithContentDescription("Show less of the synopsis").performScrollTo().performClick()
        onNodeWithContentDescription("Show the whole synopsis").assertIsDisplayed()

        assertEquals(listOf<MediaEvent>(MediaEvent.SynopsisToggled, MediaEvent.SynopsisToggled), events)
    }

    @Test
    fun aSynopsisOfFiveLinesIsWhole() = runComposeUiTest {
        show(testTop.copy(description = List(5) { "Line $it" }.joinToString("<br>")))

        onNodeWithText("Line 4", substring = true).assertIsDisplayed()
        onNodeWithContentDescription("Show the whole synopsis").assertDoesNotExist()
    }

    @Test
    fun genresAndTheTrailerOpen() = runComposeUiTest {
        show(
            testTop.copy(trailer = Trailer("https://www.youtube.com/watch?v=t", "YouTube", thumbnail = null)),
            listOf("Drama"),
        )

        onNodeWithText("Drama").performClick()
        onNodeWithContentDescription("Watch the trailer on YouTube").performClick()

        assertEquals(
            listOf<MediaEvent>(
                MediaEvent.GenreClicked("Drama"),
                MediaEvent.LinkClicked("https://www.youtube.com/watch?v=t"),
            ),
            events,
        )
    }

    @Test
    fun theFactsPeopleLookForComeFirstAndTheOthersWhenAskedFor() = runComposeUiTest {
        val top = testTop.copy(
            startDate = PartialDate(2026, 1, 9),
            endDate = PartialDate(2026, 3),
            season = Season(MediaSeason.WINTER, 2026),
            studios = listOf(MediaStudio(1, "Pier")),
            producers = listOf(MediaStudio(2, "Harbour"), MediaStudio(3, "Lamplight")),
            source = MediaSource.LIGHT_NOVEL,
            synonyms = listOf("One", "Two"),
        )
        show(top)

        val first = listOf(
            // 22:00 on the 17th in UTC.
            "Next airing" to "Episode 7 · Jan 18, 2026, ",
            "Season" to "Winter 2026",
            "Source" to "Light novel",
            "Studios" to "Pier",
        )
        val others = listOf(
            "Producers" to "Harbour",
            "Format" to "TV",
            "Episodes" to "12 episodes",
            "Duration" to "24 min per episode",
            "Status" to "Airing",
            "Start date" to "Jan 9, 2026",
            "End date" to "Mar 2026",
            "Romaji title" to "Tomoshibi",
            "English title" to "Lantern",
            "Native title" to "灯火",
            "Synonyms" to "One\nTwo",
        )
        assertInOrder(first)
        for ((label) in others) onNodeWithText(label).assertDoesNotExist()

        onNodeWithText("More info").performScrollTo().performClick()
        assertInOrder(first + others)

        onNodeWithText("Winter 2026").performScrollTo().performClick()
        for (studio in listOf("Pier", "Lamplight")) onNodeWithText(studio).performScrollTo().performClick()
        onNodeWithText("Less info").performScrollTo().performClick()
        onNodeWithText("Format").assertDoesNotExist()
        assertEquals(
            listOf(
                MediaEvent.InfoToggled,
                MediaEvent.SeasonClicked,
                MediaEvent.PersonClicked(PersonKind.STUDIO, 1),
                MediaEvent.PersonClicked(PersonKind.STUDIO, 3),
                MediaEvent.InfoToggled,
            ),
            events,
        )
    }

    private fun ComposeUiTest.assertInOrder(rows: List<Pair<String, String>>) {
        val tops = rows.map { (label, value) ->
            // The hero has the English title too.
            onAllNodesWithText(value, substring = value.endsWith(", ")).onLast().assertExists()
            onNodeWithText(label).fetchSemanticsNode().positionInRoot.y
        }
        assertEquals(tops.sorted().distinct(), tops)
    }

    @Test
    fun foldingALongCardGoesBackToItsBeginning() = runComposeUiTest {
        show(testTop.copy(description = List(90) { "Line $it" }.joinToString("<br>")))

        onNodeWithContentDescription("Show the whole synopsis").performScrollTo().performClick()
        onNodeWithContentDescription("Show less of the synopsis").performScrollTo().performClick()

        onNodeWithText("Line 0", substring = true).assertIsDisplayed()
        onNodeWithContentDescription("Show the whole synopsis").assertIsDisplayed()
    }

    @Test
    fun aTapOnACutOffSynopsisUnfoldsItAndNeverFoldsIt() = runComposeUiTest {
        show(testTop.copy(description = List(9) { "Line $it" }.joinToString("<br>")))

        val text = onNodeWithText("Line 0", substring = true)
        text.performTouchInput { click() }
        text.performTouchInput { click() }

        assertEquals(listOf<MediaEvent>(MediaEvent.SynopsisToggled), events)
    }

    @Test
    fun aMangaCanBeReadWhereItsLinksSay() = runComposeUiTest {
        show(testTop.copy(links = Links), media = testMedia.copy(type = MediaType.MANGA))

        onNodeWithText("Where to read").assertExists()
        onNodeWithText("Where to watch").assertDoesNotExist()
    }

    @Test
    fun theBarHasTheTitleOnceItScrolledAwayAndGoesBackToTheTop() = runComposeUiTest {
        show(testTop.copy(description = "Line<br>".repeat(90), links = Links))
        val hero = onNode(hasText("Lantern") and isHeading())
        hero.assertIsDisplayed()

        onNodeWithContentDescription("Official Site · Japanese").performScrollTo()
        // Only the unfolded page is longer than the window.
        onNodeWithContentDescription("Show the whole synopsis").performScrollTo().performClick()
        onNodeWithContentDescription("Official Site · Japanese").performScrollTo()
        waitForIdle()
        hero.assertIsNotDisplayed()

        onRoot().performTouchInput { click(Offset(centerX, 32.dp.toPx())) }
        waitForIdle()
        hero.assertIsDisplayed()
    }

    @Test
    fun aMangaHasChaptersAndVolumesAndWhatIsUnknownIsLeftOut() = runComposeUiTest {
        val manga = testMedia.copy(
            type = MediaType.MANGA,
            format = MediaFormat.MANGA,
            title = MediaTitle(romaji = "Tomoshibi", english = null, native = " "),
            episodes = null,
            chapters = 34,
            volumes = 1,
            nextAiringEpisode = null,
        )
        show(MediaTop(null, null, null, null, null), media = manga)
        onNodeWithText("More info").performScrollTo().performClick()

        for (shown in listOf("34 chapters", "1 volume", "Publishing")) onNodeWithText(shown).assertExists()
        val unknown = listOf(
            "Episodes", "Duration", "Next airing", "Start date", "End date", "Season", "Studios", "Producers", "Source",
            "English title", "Native title", "Synonyms", "Links",
        )
        for (label in unknown) onNodeWithText(label).assertDoesNotExist()
    }

    @Test
    fun anEpisodeThatHasAiredIsNotTheNextOne() = runComposeUiTest {
        show(testTop, now = TestStart + 3.days)

        onNodeWithText("Next airing").assertDoesNotExist()
    }

    @Test
    fun aMovieLastsAsLongAsItsOnlyEpisode() = runComposeUiTest {
        show(testTop.copy(duration = 107), media = testMedia.copy(format = MediaFormat.MOVIE, episodes = 1))
        onNodeWithText("More info").performScrollTo().performClick()

        onAllNodesWithText("1h 47m").onLast().assertExists()
    }

    @Test
    fun tenTagsShowAndThenAllAndSpoilersOnlyWhenAskedFor() = runComposeUiTest {
        val tags = List(12) { MediaTag("Tag $it", 90 - it, "About $it", isSpoiler = false) } +
            List(2) { MediaTag("Secret $it", rank = null, description = null, isSpoiler = true) }
        show(testTop.copy(tags = tags))

        onNodeWithText("Tag 9 · 81%").assertExists()
        onNodeWithText("Tag 10 · 80%").assertDoesNotExist()
        onNodeWithText("Secret 0").assertDoesNotExist()

        onNodeWithContentDescription("Show all tags").performScrollTo().performClick()
        onNodeWithText("Tag 11 · 79%").assertExists()
        onNodeWithText("Show spoilers").performScrollTo().performClick()
        onNodeWithText("Secret 1").performScrollTo().performClick()
        onNodeWithText("Hide spoilers").performScrollTo().performClick()
        onNodeWithText("Secret 0").assertDoesNotExist()
        onNodeWithContentDescription("Show fewer tags").performScrollTo().performClick()
        onNodeWithText("Tag 10 · 80%").assertDoesNotExist()

        assertEquals(MediaEvent.TagClicked("Secret 1"), events[2])
    }

    @Test
    fun spoilersHaveTheirPlacesAmongTheTagsByRank() = runComposeUiTest {
        // The third and the last one of twelve.
        val tags = List(12) { MediaTag("Tag", 99 - it, description = null, isSpoiler = it == 2 || it == 11) }
        show(testTop.copy(tags = tags))
        assertEquals(List(10) { 99 - it } - 97, shownRanks())

        onNodeWithText("Show spoilers").performScrollTo().performClick()
        assertEquals(List(10) { 99 - it }, shownRanks())

        onNodeWithContentDescription("Show all tags").performScrollTo().performClick()
        assertEquals(List(12) { 99 - it }, shownRanks())

        onNodeWithText("Hide spoilers").performScrollTo().performClick()
        assertEquals(List(12) { 99 - it } - 97 - 88, shownRanks())
    }

    private fun ComposeUiTest.shownRanks(): List<Int> {
        waitForIdle()
        return onAllNodesWithText("Tag · ", substring = true).fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.Text].first().text.filter(Char::isDigit).toInt() }
    }

    @Test
    fun aLongPressAndAMouseShowWhatATagMeans() {
        for (withMouse in listOf(false, true)) {
            runComposeUiTest {
                show(testTop.copy(tags = listOf(MediaTag("Food", 90, "About food", isSpoiler = false))))
                val tag = onNodeWithText("Food · 90%").performScrollTo()
                onNodeWithText("About food").assertDoesNotExist()

                if (withMouse) tag.performMouseInput { moveTo(center) } else tag.performTouchInput { longClick() }

                onNodeWithText("About food").assertIsDisplayed()
            }
        }
        assertEquals(emptyList<MediaEvent>(), events)
    }

    @Test
    fun aLinkSaysItsSiteAndLanguageAndOpens() = runComposeUiTest {
        show(testTop.copy(links = Links))

        onNodeWithText("Stream").performScrollTo().performClick()
        onNodeWithContentDescription("Official Site · Japanese").performScrollTo().performClick()

        assertEquals(Links.map<MediaLink, MediaEvent> { MediaEvent.LinkClicked(it.url) }, events)
    }

    @Test
    fun aLinkHasTheShortCodeOfItsLanguageOrTheNameWithoutOne() = runComposeUiTest {
        assertEquals(listOf("JP", "Klingon"), listOf("Japanese", "Klingon").map(::languageCode))
        show(testTop.copy(links = Links))

        // A screen reader says the name.
        onNodeWithContentDescription("Official Site · Japanese").assertExists()
    }

    @Test
    fun genresStayInOneLineThatScrolls() = runComposeUiTest {
        val genres = List(20) { "Genre $it" }
        show(testTop, genres)

        val tops = genres.map { onNodeWithText(it).getUnclippedBoundsInRoot().top }
        assertEquals(1, tops.distinct().size)
        onNodeWithText("Genre 19").performScrollTo().performClick()
        assertEquals(listOf<MediaEvent>(MediaEvent.GenreClicked("Genre 19")), events)
    }

    @Test
    fun theKeyboardReachesEverything() = runComposeUiTest {
        val top = testTop.copy(
            description = "It was <span class='markdown_spoiler'><span>the clerk</span></span>, says " +
                "<a href='https://example.com/mia'>Mia</a>." + "<br>And on".repeat(9),
            trailer = Trailer("https://example.com/trailer", "YouTube", thumbnail = null),
            season = Season(MediaSeason.WINTER, 2026),
            tags = listOf(
                MediaTag("Food", 90, "About food", isSpoiler = false),
                MediaTag("Ghost", 80, description = null, isSpoiler = true),
            ),
            links = Links,
        )
        show(top, listOf("Drama"))

        // The two buttons at the top, and the title.
        repeat(4) { press(Key.Tab) }
        press(Key.Enter)
        // Past the text, which is there for a selection.
        repeat(2) { press(Key.Tab) }
        // The spoiler gives its place to the link after it.
        press(Key.Enter)
        press(Key.Enter)
        val rest = listOf(
            MediaEvent.SynopsisToggled,
            MediaEvent.LinkClicked("https://example.com/trailer"),
            MediaEvent.SeasonClicked,
            MediaEvent.InfoToggled,
            MediaEvent.SpoilerTagsToggled,
            MediaEvent.TagClicked("Food"),
            MediaEvent.TagClicked("Ghost"),
            MediaEvent.LinkClicked(Links[0].url),
            MediaEvent.LinkClicked(Links[1].url),
        )
        for (event in rest) {
            press(Key.Tab)
            // The facts are there for a selection as well.
            if (event == MediaEvent.SeasonClicked) press(Key.Tab)
            press(Key.Enter)
        }

        val first = listOf(
            MediaEvent.GenreClicked("Drama"),
            MediaEvent.SpoilerClicked(0),
            MediaEvent.LinkClicked("https://example.com/mia"),
        )
        assertEquals<List<MediaEvent>>(first + rest, events)
    }

    private fun ComposeUiTest.press(key: Key) {
        onAllNodes(isRoot()).onLast().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.show(
        top: MediaTop,
        genres: List<String> = emptyList(),
        media: MediaCard = testMedia,
        now: Instant = TestStart,
    ) {
        val page = MediaState.Page(
            media = media.copy(genres = genres),
            titleLanguage = TitleLanguage.ENGLISH,
            top = TopContent.Loaded(top),
            now = now,
            timeZone = TestTimeZone,
        )
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                KeyboardShortcutRoot(actions = emptyMap()) {
                    MediaScreen(page.copy(unfolded = unfolded), onEvent = ::onEvent)
                }
            }
        }
    }

    /** As the ViewModel does, and without what the page asks for by itself. */
    private fun onEvent(event: MediaEvent) {
        if (event == MediaEvent.LowerSectionsNear) return
        events += event
        if (event is MediaEvent.Unfold) unfolded = unfolded.after(event)
    }
}

private val Links = listOf(
    MediaLink("https://example.com/stream", "Stream", language = null, isStreaming = true),
    MediaLink("https://example.com/", "Official Site", language = "Japanese", isStreaming = false),
)
