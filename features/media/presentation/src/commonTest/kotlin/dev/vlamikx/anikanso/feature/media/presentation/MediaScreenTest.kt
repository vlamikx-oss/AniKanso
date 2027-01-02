// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import dev.vlamikx.anikanso.core.designsystem.component.LocalBlurAdultCovers
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.TestTimeZone
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.profile.api.Heart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days

/** Media details. On the JVM it runs with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class)
class MediaScreenTest {

    private val events = mutableListOf<MediaEvent>()
    private val page = MediaState.Page(
        media = testMedia,
        titleLanguage = TitleLanguage.ENGLISH,
        top = TopContent.Loaded(testTop),
        now = TestStart,
        timeZone = TestTimeZone,
    )

    private val withPictures = page.copy(
        media = testMedia.copy(cover = testMedia.cover.copy(large = "https://example.com/cover.png")),
        top = TopContent.Loaded(testTop.copy(bannerImage = "https://example.com/banner.png")),
    )

    @Test
    fun theHeroAndEachNumberSayWhatTheyAre() = runComposeUiTest {
        show(page)

        onNode(hasText("Lantern") and isHeading()).assertIsDisplayed()
        onNodeWithText("TV\u00A0· 12 episodes\u00A0· Airing").assertIsDisplayed()
        val tiles = mapOf(
            "Ep 7 in 2d 4h" to "Episode 7 airs in 2d 4h",
            "84%" to "Average score: 84%",
            "85%" to "Mean score: 85%",
            "125k" to "Popularity: 125k",
            "3.6k" to "Favourites: 3.6k",
        )
        for (hint in tiles.values) onNodeWithContentDescription(hint).assertExists()
    }

    @Test
    fun theBannerFillsAWideWindowAndTheRestStaysInTheMiddle() = runComposeUiTest {
        show(withPictures, windowWidth = 1700.dp)

        val banner = onNodeWithTag(TestTags.BANNER).getUnclippedBoundsInRoot()
        val cover = onNodeWithTag(TestTags.COVER).getUnclippedBoundsInRoot()
        assertEquals(1700.dp, banner.width)
        // The pane of 840 dp, and the margin in it.
        assertEquals((1700.dp - 840.dp) / 2 + 16.dp, cover.left - banner.left)
    }

    @Test
    fun aViewerTogglesTheHeartInTheBar() = runComposeUiTest {
        show(page.copy(favourite = Heart(isFavourite = true, canToggle = true)))

        onNodeWithContentDescription("Favourite").assertIsOn().assertIsEnabled().performClick()

        assertEquals(listOf<MediaEvent>(MediaEvent.HeartClicked), events)
    }

    @Test
    fun aHeartThatCannotBeTappedSaysWhy() {
        val blocked = TopContent.Loaded(testTop.copy(isFavouriteBlocked = true))
        val hearts = mapOf(
            "Favourite. You’re offline" to page.copy(favourite = Heart(isFavourite = false, canToggle = false)),
            "Can’t be a favourite" to page.copy(
                favourite = Heart(isFavourite = false, canToggle = true),
                top = blocked,
            ),
        )
        for ((hint, state) in hearts) {
            runComposeUiTest {
                show(state)
                onNodeWithContentDescription(hint).assertIsNotEnabled()
            }
        }
    }

    @Test
    fun aGuestHasNoHeart() = runComposeUiTest {
        show(page)

        onNodeWithContentDescription("Share").assertExists()
        onNodeWithContentDescription("Favourite").assertDoesNotExist()
    }

    @Test
    fun aTileWithoutAValueIsLeftOut() = runComposeUiTest {
        val media = testMedia.copy(weightedScore = null, nextAiringEpisode = null)
        show(page.copy(media = media, top = TopContent.Loaded(testTop.copy(meanScore = null, favourites = null))))

        onNodeWithContentDescription("Popularity: 125k").assertExists()
        for (hint in listOf("Episode", "Average score", "Mean score", "Favourites")) {
            onNodeWithContentDescription(hint, substring = true).assertDoesNotExist()
        }
    }

    @Test
    fun anEpisodeThatHasAiredIsNoLongerNext() = runComposeUiTest {
        show(page.copy(now = TestStart + 3.days))

        onNodeWithContentDescription("Episode 7", substring = true).assertDoesNotExist()
        onNodeWithContentDescription("Average score: 84%").assertExists()
    }

    @Test
    fun theFactsHaveTheWordsOfTheType() {
        val anime = testMedia.copy(episodes = null)
        val manga = testMedia.copy(type = MediaType.MANGA, format = MediaFormat.MANGA, episodes = null, chapters = 34)
        val movie = testMedia.copy(format = MediaFormat.MOVIE, episodes = 1, status = MediaStatus.FINISHED)
        val facts = listOf(
            Triple(manga, null, "Manga\u00A0· 34 chapters\u00A0· Publishing"),
            Triple(
                manga.copy(status = MediaStatus.NOT_YET_RELEASED),
                null,
                "Manga\u00A0· 34 chapters\u00A0· Not yet published",
            ),
            Triple(anime.copy(status = MediaStatus.NOT_YET_RELEASED), 24, "TV\u00A0· Not yet aired"),
            Triple(anime.copy(status = MediaStatus.HIATUS), 24, "TV\u00A0· On hiatus"),
            Triple(anime.copy(status = MediaStatus.CANCELLED), 24, "TV\u00A0· Cancelled"),
            Triple(movie, 107, "Movie\u00A0· 1h 47m\u00A0· Finished"),
            Triple(movie, 120, "Movie\u00A0· 2h\u00A0· Finished"),
            Triple(movie, 24, "Movie\u00A0· 24 min\u00A0· Finished"),
            Triple(movie, null, "Movie\u00A0· 1 episode\u00A0· Finished"),
        )
        for ((media, duration, line) in facts) {
            runComposeUiTest {
                show(page.copy(media = media, top = TopContent.Loaded(testTop.copy(duration = duration))))
                onNodeWithText(line).assertExists()
            }
        }
    }

    @Test
    fun largeNumbersAreShort() {
        val counts = mapOf(
            950 to "950",
            1_000 to "1k",
            9_999 to "9.9k",
            12_345 to "12k",
            999_999 to "999k",
            1_234_567 to "1.2M",
            12_345_678 to "12M",
        )
        for ((count, text) in counts) {
            runComposeUiTest {
                show(page.copy(top = TopContent.Loaded(testTop.copy(popularity = count))))
                onNodeWithContentDescription("Popularity: $text").assertExists()
            }
        }
    }

    @Test
    fun aTapOnTheBlurredCoverOrBannerRevealsBoth() = runComposeUiTest {
        show(withPictures.copy(media = withPictures.media.copy(isAdult = true)))

        onNodeWithContentDescription("Show cover").performClick()
        // Beside the buttons at the top, and above the cover.
        onNodeWithTag("media-banner").performTouchInput { click(topCenter.copy(y = height / 2f)) }

        assertEquals(listOf<MediaEvent>(MediaEvent.BlurredClicked, MediaEvent.BlurredClicked), events)
    }

    @Test
    fun aTapOpensTheCoverOrTheBannerWhole() = runComposeUiTest {
        show(withPictures)

        onNodeWithContentDescription("View the cover").performClick()
        // Beside the buttons at the top, and above the cover.
        onNodeWithContentDescription("View the banner").performTouchInput { click(topCenter.copy(y = height / 2f)) }

        assertEquals(
            listOf<MediaEvent>(MediaEvent.PictureClicked(Picture.Cover), MediaEvent.PictureClicked(Picture.Banner)),
            events,
        )
    }

    @Test
    fun anOpenedPictureSaysWhatItIsAndCloses() {
        for ((picture, name) in mapOf(Picture.Cover to "Cover of Lantern", Picture.Banner to "Banner of Lantern")) {
            events.clear()
            runComposeUiTest {
                show(withPictures.copy(unfolded = Unfolded(picture = picture)))
                onNodeWithContentDescription(name).assertExists()
                onNodeWithContentDescription("Close").performClick()
            }
            assertEquals(listOf<MediaEvent>(MediaEvent.PictureClosed), events)
        }
    }

    @Test
    fun whatHasNoPictureIsNoButton() = runComposeUiTest {
        show(page)

        for (tag in listOf("media-cover", "media-banner")) onNodeWithTag(tag).assertHasNoClickAction()
    }

    @Test
    fun aTapOnTheTitleOpensAniList() = runComposeUiTest {
        show(page)

        onNode(hasText("Lantern") and isHeading()).performClick()

        assertEquals(listOf<MediaEvent>(MediaEvent.OpenOnAniListClicked), events)
    }

    @Test
    fun theButtonAtTheTopSharesTheLinkOrCopiesIt() {
        for ((canShare, label) in listOf(true to "Share", false to "Copy link")) {
            events.clear()
            runComposeUiTest {
                show(page, canShare = canShare)
                onNodeWithContentDescription(label).performClick()
            }
            assertEquals(listOf<MediaEvent>(MediaEvent.ShareClicked), events)
        }
    }

    @Test
    fun theKeyboardReachesTheButtonsFirst() = runComposeUiTest {
        show(withPictures.copy(media = withPictures.media.copy(isAdult = true)))

        // The two buttons at the top, the banner, the cover and the title.
        repeat(5) {
            press(Key.Tab)
            press(Key.Enter)
        }
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }

        assertEquals(
            listOf(
                MediaEvent.BackClicked,
                MediaEvent.ShareClicked,
                MediaEvent.BlurredClicked,
                MediaEvent.BlurredClicked,
                MediaEvent.OpenOnAniListClicked,
                MediaEvent.Refresh,
            ),
            events,
        )
    }

    @Test
    fun aHiddenTitleSaysWhatToDo() {
        for ((isGuest, button, event) in listOf<Triple<Boolean, String, MediaEvent>>(
            Triple(true, "Log in", MediaEvent.LogInClicked),
            Triple(false, "Settings", MediaEvent.SettingsClicked),
        )) {
            events.clear()
            runComposeUiTest {
                show(MediaState.Hidden(isGuest))
                onNodeWithText("Adult content is hidden").assertIsDisplayed()
                onNodeWithText("Turn it on in Settings").run {
                    if (isGuest) assertDoesNotExist() else assertIsDisplayed()
                }
                onNodeWithText(button).performClick()
            }
            assertEquals(listOf(event), events)
        }
    }

    @Test
    fun aTitleThatIsNotFoundOffersNoRetry() {
        for (state in listOf(MediaState.NotFound, page.copy(top = TopContent.NotFound))) {
            runComposeUiTest {
                show(state)
                onNodeWithText("Couldn’t find this on AniList").assertExists()
                onNodeWithText("Retry").assertDoesNotExist()
            }
        }
    }

    @Test
    fun aFailureIsRetried() {
        for (state in listOf(
            MediaState.Failed(LoadFailure.Offline),
            page.copy(top = TopContent.Failed(LoadFailure.Offline)),
        )) {
            events.clear()
            runComposeUiTest {
                show(state)
                onNodeWithText("You’re offline").assertExists()
                onNodeWithText("Retry").performClick()
            }
            assertEquals(listOf<MediaEvent>(MediaEvent.Retry), events)
        }
    }

    @Test
    fun pullingDownRefreshes() = runComposeUiTest {
        show(page)

        onNodeWithTag("media-screen").performTouchInput { swipeDown(startY = centerY) }
        waitForIdle()

        assertTrue(MediaEvent.Refresh in events)
    }

    @Test
    fun largeTextPutsTheTitleBelowTheCover() = runComposeUiTest {
        show(page, fontScale = 2f)

        val cover = onNodeWithTag("media-cover").getUnclippedBoundsInRoot()
        val title = onNode(hasText("Lantern") and isHeading()).getUnclippedBoundsInRoot()
        assertTrue(title.top >= cover.bottom)
        assertEquals(cover.left, title.left)
    }

    @Test
    fun beforeTheDeviceIsReadNothingIsDrawn() = runComposeUiTest {
        show(MediaState.Opening)

        onNodeWithTag("media-screen").assertDoesNotExist()
        onAllNodesWithContentDescription("Back").fetchSemanticsNodes().let { assertEquals(0, it.size) }
    }

    /** Without what the page asks for by itself. */
    private fun onEvent(event: MediaEvent) {
        if (event != MediaEvent.LowerSectionsNear) events += event
    }

    private fun ComposeUiTest.press(key: Key) {
        // An open menu is a root of its own, on top of the screen's.
        onAllNodes(isRoot()).onLast().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.show(
        state: MediaState,
        canShare: Boolean = true,
        blurAdultCovers: Boolean = true,
        fontScale: Float = 1f,
        windowWidth: Dp = Dp.Unspecified,
    ) = setContent {
        CompositionLocalProvider(
            LocalBlurAdultCovers provides blurAdultCovers,
            LocalDensity provides Density(LocalDensity.current.density, fontScale),
        ) {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                // The app's root, which runs the shortcuts and moves the focus with the arrow keys.
                KeyboardShortcutRoot(actions = emptyMap()) {
                    MediaScreen(state, ::onEvent, Modifier.requiredWidth(windowWidth), canShare)
                }
            }
        }
    }
}
