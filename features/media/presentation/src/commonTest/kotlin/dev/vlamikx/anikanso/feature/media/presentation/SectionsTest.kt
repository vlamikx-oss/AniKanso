// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaSource
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PartialDate
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.TestTimeZone
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.feature.media.domain.MediaLink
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
    fun aLongSynopsisHasMoreAndLess() = runComposeUiTest {
        show(testTop.copy(description = List(9) { "Line $it" }.joinToString("<br>")))

        onNodeWithText("More").performClick()
        onNodeWithText("Less").performClick()
        onNodeWithText("More").assertIsDisplayed()

        assertEquals(listOf<MediaEvent>(MediaEvent.SynopsisToggled, MediaEvent.SynopsisToggled), events)
    }

    @Test
    fun aSynopsisOfFiveLinesIsWhole() = runComposeUiTest {
        show(testTop.copy(description = List(5) { "Line $it" }.joinToString("<br>")))

        onNodeWithText("Line 4", substring = true).assertIsDisplayed()
        onNodeWithText("More").assertDoesNotExist()
    }

    @Test
    fun genresAndTheTrailerOpen() = runComposeUiTest {
        show(testTop.copy(trailer = Trailer("https://www.youtube.com/watch?v=t", thumbnail = null)), listOf("Drama"))

        onNodeWithText("Drama").performClick()
        onNodeWithContentDescription("Watch the trailer").performClick()

        assertEquals(
            listOf<MediaEvent>(
                MediaEvent.GenreClicked("Drama"),
                MediaEvent.LinkClicked("https://www.youtube.com/watch?v=t"),
            ),
            events,
        )
    }

    @Test
    fun theFactsComeInTheirOrder() = runComposeUiTest {
        val top = testTop.copy(
            startDate = PartialDate(2026, 1, 9),
            endDate = PartialDate(2026, 3),
            season = Season(MediaSeason.WINTER, 2026),
            studios = listOf("Pier"),
            producers = listOf("Harbour", "Lamplight"),
            source = MediaSource.LIGHT_NOVEL,
            synonyms = listOf("One", "Two"),
        )
        show(top)

        val rows = listOf(
            "Format" to "TV",
            "Episodes" to "12 episodes",
            "Duration" to "24 min per episode",
            "Status" to "Airing",
            // 22:00 on the 17th in UTC.
            "Next airing" to "Episode 7 · Jan 18, 2026, ",
            "Start date" to "Jan 9, 2026",
            "End date" to "Mar 2026",
            "Season" to "Winter 2026",
            "Studios" to "Pier",
            "Producers" to "Harbour, Lamplight",
            "Source" to "Light novel",
            "Romaji title" to "Tomoshibi",
            "English title" to "Lantern",
            "Native title" to "灯火",
            "Synonyms" to "One, Two",
        )
        val tops = rows.map { (label, value) ->
            // The hero has the English title too.
            onAllNodesWithText(value, substring = value.endsWith(", ")).onLast().assertExists()
            onNodeWithText(label).fetchSemanticsNode().positionInRoot.y
        }
        assertEquals(tops.sorted().distinct(), tops)

        onNodeWithText("Winter 2026").performScrollTo().performClick()
        assertEquals(listOf<MediaEvent>(MediaEvent.SeasonClicked), events)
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
        show(MediaTop(null, null, null, null, null, season = Season(MediaSeason.WINTER, 2026)), media = manga)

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

        onNodeWithText("1h 47m").assertExists()
    }

    @Test
    fun tenTagsShowAndThenAllAndSpoilersOnlyWhenAskedFor() = runComposeUiTest {
        val tags = List(12) { MediaTag("Tag $it", 90 - it, "About $it", isSpoiler = false) } +
            List(2) { MediaTag("Secret $it", rank = null, description = null, isSpoiler = true) }
        show(testTop.copy(tags = tags))

        onNodeWithText("Tag 9 · 81%").assertExists()
        onNodeWithText("Tag 10 · 80%").assertDoesNotExist()
        onNodeWithText("Secret 0").assertDoesNotExist()

        onNodeWithText("More").performScrollTo().performClick()
        onNodeWithText("Tag 11 · 79%").assertExists()
        onNodeWithText("Show 2 spoiler tags").performScrollTo().performClick()
        onNodeWithText("Secret 1").performScrollTo().performClick()
        onNodeWithText("Hide spoiler tags").performScrollTo().performClick()
        onNodeWithText("Secret 0").assertDoesNotExist()
        onNodeWithText("Less").performScrollTo().performClick()
        onNodeWithText("Tag 10 · 80%").assertDoesNotExist()

        assertEquals(MediaEvent.TagClicked("Secret 1"), events[2])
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
        onNodeWithText("Official Site · Japanese").performScrollTo().performClick()

        assertEquals(Links.map<MediaLink, MediaEvent> { MediaEvent.LinkClicked(it.url) }, events)
    }

    @Test
    fun theKeyboardReachesEverything() = runComposeUiTest {
        val top = testTop.copy(
            description = "It was <span class='markdown_spoiler'><span>the clerk</span></span>, says " +
                "<a href='https://example.com/mia'>Mia</a>." + "<br>And on".repeat(9),
            trailer = Trailer("https://example.com/trailer", thumbnail = null),
            season = Season(MediaSeason.WINTER, 2026),
            tags = listOf(
                MediaTag("Food", 90, "About food", isSpoiler = false),
                MediaTag("Ghost", 80, description = null, isSpoiler = true),
            ),
            links = Links,
        )
        show(top, listOf("Drama"))

        // The two buttons at the top, and the text for a selection.
        repeat(3) { press(Key.Tab) }
        press(Key.Tab)
        // The spoiler gives its place to the link after it.
        press(Key.Enter)
        press(Key.Enter)
        val rest = listOf(
            MediaEvent.SynopsisToggled,
            MediaEvent.GenreClicked("Drama"),
            MediaEvent.LinkClicked("https://example.com/trailer"),
            MediaEvent.SeasonClicked,
            MediaEvent.TagClicked("Food"),
            MediaEvent.SpoilerTagsToggled,
            MediaEvent.LinkClicked(Links[0].url),
            MediaEvent.LinkClicked(Links[1].url),
        )
        repeat(rest.size) {
            press(Key.Tab)
            press(Key.Enter)
        }

        val first = listOf(MediaEvent.SpoilerClicked(0), MediaEvent.LinkClicked("https://example.com/mia"))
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

    /** As the ViewModel does. */
    private fun onEvent(event: MediaEvent) {
        events += event
        unfolded = when (event) {
            MediaEvent.SynopsisToggled -> unfolded.copy(synopsis = !unfolded.synopsis)
            is MediaEvent.SpoilerClicked -> unfolded.copy(spoilers = unfolded.spoilers + event.index)
            MediaEvent.AllTagsToggled -> unfolded.copy(allTags = !unfolded.allTags)
            MediaEvent.SpoilerTagsToggled -> unfolded.copy(spoilerTags = !unfolded.spoilerTags)
            else -> unfolded
        }
    }
}

private val Links = listOf(
    MediaLink("https://example.com/stream", "Stream", language = null),
    MediaLink("https://example.com/", "Official Site", language = "Japanese"),
)
