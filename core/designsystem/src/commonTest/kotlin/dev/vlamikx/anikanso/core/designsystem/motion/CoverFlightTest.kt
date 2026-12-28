// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.CoverImage
import dev.vlamikx.anikanso.core.designsystem.component.StoredImage
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A list that shows one title twice, and the title's page with a larger cover further down. */
@OptIn(ExperimentalTestApi::class)
class CoverFlightTest {

    private var page by mutableStateOf(false)

    @Test
    fun theOpenedCoverGrowsIntoThePageAndBack() = runComposeUiTest {
        showScreens()

        mainClock.autoAdvance = false
        onNodeWithTag("first").performClick()
        advanceHalfway()
        assertTrue(width("page") in BetweenSizes, "the page at ${width("page")}")
        // Its twin stays where it is.
        assertEquals(Small, width("second"))

        mainClock.autoAdvance = true
        assertEquals(Large, width("page"))

        mainClock.autoAdvance = false
        page = false
        advanceHalfway()
        assertTrue(width("first") in BetweenSizes, "back at ${width("first")}")
        assertEquals(Small, width("second"))

        mainClock.autoAdvance = true
        assertEquals(Small, width("first"))
    }

    @Test
    fun aPageThatNoCoverOpenedHasItsOwnInPlace() = runComposeUiTest {
        showScreens()

        mainClock.autoAdvance = false
        page = true
        advanceHalfway()

        assertEquals(Large, width("page"))
        assertEquals(Small, width("first"))
    }

    @Test
    fun withAnimationsRemovedThePageIsThereAtOnce() = runComposeUiTest(ComposeUiTestConfig(effectContext = NoMotion)) {
        showScreens()

        mainClock.autoAdvance = false
        onNodeWithTag("first").performClick()
        repeat(FEW_FRAMES) { mainClock.advanceTimeByFrame() }

        assertEquals(Large, width("page"))
    }

    private fun ComposeUiTest.showScreens() = setContent {
        AniKansoTheme {
            CoverFlightLayout {
                val saved = rememberSaveableStateHolder()
                AnimatedContent(
                    targetState = page,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = { fadeIn(tween(SCREEN_CHANGE)) togetherWith fadeOut(tween(SCREEN_CHANGE)) },
                ) { isPage ->
                    CoverFlightScreen(this) {
                        saved.SaveableStateProvider(isPage) { if (isPage) Page() else List() }
                    }
                }
            }
        }
    }

    @Composable
    private fun List() = Column {
        Card("first")
        Card("second")
    }

    @Composable
    private fun Card(name: String) {
        val departure = rememberCoverDeparture(MEDIA_ID)
        Box(Modifier.testTag(name).clickable(onClick = departure.opening { page = true })) {
            CoverImage(NoPicture, contentDescription = name, Modifier.size(Small), flight = departure.flight)
        }
    }

    /** It reads its title first, as the real one does. */
    @Composable
    private fun Page() {
        val read by produceState(false) { withFrameNanos { value = true } }
        if (!read) return
        Box(Modifier.offset(x = 100.dp, y = 300.dp)) {
            CoverImage(NoPicture, "page", Modifier.size(Large), flight = rememberCoverArrival(MEDIA_ID))
        }
    }

    /** Laid out frame by frame, as on a screen: a cover starts from where the last layout put it. */
    private fun ComposeUiTest.advanceHalfway() = repeat(HALFWAY) {
        mainClock.advanceTimeByFrame()
        onRoot().fetchSemanticsNode()
    }

    /** As it is seen, scaled. The picture itself, and not the card around it, which a merged tree would give. */
    private fun ComposeUiTest.width(name: String): Dp {
        val picture = onNodeWithContentDescription(name, useUnmergedTree = true).fetchSemanticsNode()
        return with(density) { picture.boundsInRoot.width.toDp() }
    }

    private object NoMotion : MotionDurationScale {
        override val scaleFactor = 0f
    }

    private companion object {
        const val MEDIA_ID = 1
        const val SCREEN_CHANGE = 700
        const val HALFWAY = 7
        const val FEW_FRAMES = 4
        val Small = 50.dp
        val Large = 150.dp
        val BetweenSizes = 52.dp..148.dp
        val NoPicture = StoredImage.cover(null, null, null, color = null, isAdult = false)
    }
}
