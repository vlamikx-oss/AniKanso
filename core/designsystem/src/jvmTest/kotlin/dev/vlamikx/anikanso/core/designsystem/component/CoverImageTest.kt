// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import coil3.EventListener
import coil3.Image
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.Uri
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.crossfadeMillis
import coil3.size.Size
import coil3.size.pxOrElse
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.IRect
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.Color as SkiaColor

/** What [CoverImage] loads and draws, with the desktop renderer and an image loader that never leaves the process. */
@OptIn(ExperimentalTestApi::class, DelicateCoilApi::class)
class CoverImageTest {

    private val pictures = FakePictures()

    @AfterTest
    fun forgetTheImageLoader() = SingletonImageLoader.reset()

    @Test
    fun theSizeThatStaysSharpIsLoadedAndDecodedAtTheDrawnSize() = runComposeUiTest {
        show {
            CompositionLocalProvider(LocalDensity provides Density(2.625f)) {
                CoverImage(Cover, contentDescription = null, Modifier.size(DpSize(40.dp, 56.dp)))
            }
        }

        assertEquals(listOf(Load("large", Size(105, 147))), pictures.loads)
    }

    @Test
    fun aPictureThatGrowsIsDecodedAgainAtItsNewSize() = runComposeUiTest {
        var size by mutableStateOf(DpSize(100.dp, 50.dp))
        show { CoverImage(Banner, contentDescription = null, Modifier.size(size)) }

        size = DpSize(200.dp, 50.dp)
        waitForIdle()

        assertEquals(listOf(Load("banner", Size(100, 50)), Load("banner", Size(200, 50))), pictures.loads)
    }

    @Test
    fun aPictureThatGrowsStaysWhenItsLargerSizeCannotBeLoaded() = runComposeUiTest {
        var size by mutableStateOf(100.dp)
        show { CoverImage(Cover, contentDescription = null, Modifier.size(size)) }
        waitUntilFadedIn()

        pictures.outcome = Outcome.Failure
        size = 200.dp
        waitForIdle()

        assertEquals(listOf("medium", "large"), pictures.loads.map { it.url })
        assertSharp()
    }

    @Test
    fun aPictureThatGrowsDoesNotFadeInAgain() = runComposeUiTest {
        var size by mutableStateOf(100.dp)
        show { CoverImage(Cover, contentDescription = null, Modifier.size(size)) }
        waitUntilFadedIn()

        size = 200.dp
        waitForIdle()

        assertEquals(0, pictures.successes.last().request.crossfadeMillis)
        assertSharp()
    }

    @Test
    fun theCoversColourShowsWhileItLoads() = runComposeUiTest {
        pictures.outcome = Outcome.Loading

        show { CoverImage(Cover, contentDescription = null, SquareSize) }

        assertEquals(CoverColor, pixels().center())
    }

    @Test
    fun theCoversColourStaysWhenTheLoadFails() = runComposeUiTest {
        pictures.outcome = Outcome.Failure

        show { CoverImage(Cover, contentDescription = null, SquareSize) }

        assertEquals(CoverColor, pixels().center())
    }

    @Test
    fun aPictureWithoutAColourShowsANeutralTone() = runComposeUiTest {
        pictures.outcome = Outcome.Failure
        var neutral = Color.Unspecified

        show {
            neutral = MaterialTheme.colorScheme.surfaceContainerHighest
            CoverImage(Portrait, contentDescription = null, SquareSize)
        }

        assertEquals(neutral, pixels().center())
    }

    @Test
    fun aPictureAniListLacksShowsItsColourAndLoadsNothing() = runComposeUiTest {
        val noBanner = StoredImage.banner(url = null, CoverColor, isAdult = false)

        show { CoverImage(noBanner, contentDescription = null, SquareSize) }

        assertEquals(CoverColor, pixels().center())
        assertEquals(emptyList(), pictures.loads)
    }

    @Test
    fun aLoadedPictureFadesIn() = runComposeUiTest {
        show { CoverImage(Cover, contentDescription = null, SquareSize) }

        assertTrue(pictures.successes.single().request.crossfadeMillis > 0)
    }

    @Test
    fun aPictureFromTheMemoryCacheShowsAtOnce() = runComposeUiTest {
        var shown by mutableStateOf(true)
        show { if (shown) CoverImage(Cover, contentDescription = null, SquareSize) else Box(SquareSize) }
        shown = false
        waitForIdle()

        mainClock.autoAdvance = false
        shown = true
        mainClock.advanceTimeByFrame()

        assertSharp()
        assertEquals(DataSource.MEMORY_CACHE, pictures.successes.last().dataSource)
    }

    @Test
    fun anAdultCoverIsBlurredOnlyWhileTheSettingIsOn() = runComposeUiTest {
        var blurAdultCovers by mutableStateOf(true)
        show {
            CompositionLocalProvider(LocalBlurAdultCovers provides blurAdultCovers) {
                CoverImage(AdultCover, contentDescription = null, SquareSize)
            }
        }
        waitUntilFadedIn()
        assertBlurred()

        blurAdultCovers = false
        waitForIdle()

        assertSharp()
    }

    @Test
    fun anAdultCoverIsBlurredWhenNobodySaysWhetherToBlur() = runComposeUiTest {
        show { CoverImage(AdultCover, contentDescription = null, SquareSize) }
        waitUntilFadedIn()

        assertBlurred()
    }

    @Test
    fun revealingABlurredCoverDrawsItSharpWithoutLoadingItAgain() = runComposeUiTest {
        var revealed by mutableStateOf(false)
        show { CoverImage(AdultCover, contentDescription = null, SquareSize, revealed = revealed) }
        waitUntilFadedIn()
        assertBlurred()

        revealed = true
        waitForIdle()

        assertSharp()
        assertEquals(1, pictures.loads.size)
    }

    @Test
    fun aCoverThatIsNotAdultIsNeverBlurred() = runComposeUiTest {
        show { CoverImage(Cover, contentDescription = null, SquareSize) }
        waitUntilFadedIn()

        assertSharp()
    }

    @Test
    fun aPersonIsNeverBlurred() = runComposeUiTest {
        show { CoverImage(Portrait, contentDescription = null, SquareSize) }
        waitUntilFadedIn()

        assertSharp()
    }

    @Test
    fun theBlurStaysInsideTheShape() = runComposeUiTest {
        show { CoverImage(AdultCover, contentDescription = null, SquareSize) }
        waitUntilFadedIn()

        val pixels = pixels()
        assertEquals(Backdrop, pixels[0, 0])
        assertEquals(Backdrop, pixels[pixels.width - 1, pixels.height - 1])
    }

    private fun ComposeUiTest.show(content: @Composable () -> Unit) {
        SingletonImageLoader.setUnsafe(pictures.imageLoader())
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                Box(Modifier.testTag(COVER).background(Backdrop)) { content() }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.pixels(): PixelMap = onNodeWithTag(COVER).captureToImage().toPixelMap()

    /** The fade-in runs on the real clock. The outer edges are black and white, blurred or not, once it has ended. */
    private fun ComposeUiTest.waitUntilFadedIn() = waitUntil(timeoutMillis = 10_000) {
        pixels().let { it[1, it.height / 2].blue < 0.01f && it[it.width - 2, it.height / 2].red > 0.99f }
    }

    private fun ComposeUiTest.assertSharp() = pixels().contrast().let { assertTrue(it > 0.97f, "contrast $it") }

    private fun ComposeUiTest.assertBlurred() = pixels().contrast().let { assertTrue(it < 0.5f, "contrast $it") }
}

private const val COVER = "cover"

private val SquareSize = Modifier.size(100.dp)

private val CoverColor = Color(0xFF1A78BB)

/** What is behind the picture. */
private val Backdrop = Color.Magenta

private val Cover = StoredImage.cover("medium", "large", "extraLarge", CoverColor, isAdult = false)
private val AdultCover = StoredImage.cover("medium", "large", "extraLarge", CoverColor, isAdult = true)
private val Banner = StoredImage.banner("banner", CoverColor, isAdult = false)
private val Portrait = StoredImage.portrait("medium", "large")

private fun PixelMap.center() = this[width / 2, height / 2]

/** How much lighter the picture is just right of its middle, where black meets white, than just left of it. */
private fun PixelMap.contrast(): Float = this[width / 2 + 5, height / 2].red - this[width / 2 - 5, height / 2].red

private data class Load(val url: String, val size: Size)

private enum class Outcome { Success, Failure, Loading }

/** Answers every load as [outcome] says. A success is a picture of the size asked for, black left and white right. */
private class FakePictures(private val dispatcher: CoroutineDispatcher = Dispatchers.Unconfined) {
    var outcome = Outcome.Success
    val loads = mutableListOf<Load>()
    val successes = mutableListOf<SuccessResult>()

    private val fetcherFactory = Fetcher.Factory<Uri> { url, options, _ ->
        Fetcher {
            loads += Load(url.toString(), options.size)
            when (outcome) {
                // Marked as sampled, as a stored picture decoded at a smaller size is.
                Outcome.Success -> ImageFetchResult(blackAndWhite(options.size), isSampled = true, DataSource.NETWORK)

                Outcome.Failure -> error("No connection")

                Outcome.Loading -> awaitCancellation()
            }
        }
    }

    private val listener = object : EventListener() {
        override fun onSuccess(request: ImageRequest, result: SuccessResult) {
            successes += result
        }
    }

    fun imageLoader(): ImageLoader = ImageLoader.Builder(PlatformContext.INSTANCE)
        .components { add(fetcherFactory) }
        .eventListener(listener)
        .diskCache(null)
        .coroutineContext(dispatcher)
        .build()

    private fun blackAndWhite(size: Size): Image {
        val width = size.width.pxOrElse { 1 }
        val height = size.height.pxOrElse { 1 }
        val bitmap = Bitmap()
        bitmap.allocN32Pixels(width, height)
        bitmap.erase(SkiaColor.BLACK)
        bitmap.erase(SkiaColor.WHITE, IRect.makeLTRB(width / 2, 0, width, height))
        return bitmap.asImage()
    }
}
