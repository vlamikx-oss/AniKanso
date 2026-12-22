// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePainter
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import coil3.compose.asPainter
import coil3.request.NullRequestData
import coil3.request.SuccessResult
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactor
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorVariant
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue

/** [CoverImage] with a picture of our own, which Coil's preview handler gives it instead of loading one. */
@OptIn(ExperimentalCoilApi::class)
class CoverImageScreenshotTest : ScreenshotTest() {

    private val testCover = checkNotNull(javaClass.getResourceAsStream("/test-cover.png")).use { file ->
        BitmapFactory.decodeStream(file).asImage()
    }

    private val previewHandler = AsyncImagePreviewHandler { _, request ->
        if (request.data == NullRequestData) {
            AsyncImagePainter.State.Loading(painter = null)
        } else {
            AsyncImagePainter.State.Success(testCover.asPainter(request.context), SuccessResult(testCover, request))
        }
    }

    /** Below API 35 Robolectric draws no blur, and the goldens would show the adult cover sharp without a word. */
    @BeforeTest
    fun theBlurIsDrawn() = assertTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM)

    @Test
    fun coverImage() = captureFormFactors("CoverImage", inspectionMode = true) {
        WithTestCover { CoverImagePreview() }
    }

    @Test
    fun blurredAdultCover() = captureHero("CoverImageBlurred", revealed = false)

    @Test
    fun revealedAdultCover() = captureHero("CoverImageRevealed", revealed = true)

    private fun captureHero(name: String, revealed: Boolean) =
        captureFormFactors(name, variants = PhoneLightAndDark, inspectionMode = true) {
            WithTestCover {
                AniKansoPreview {
                    Surface(Modifier.fillMaxSize()) {
                        Box(Modifier.padding(AniKansoTheme.spacing.medium)) {
                            CoverImage(
                                image = StoredImage.cover(
                                    "medium",
                                    "large",
                                    "extraLarge",
                                    color = null,
                                    isAdult = true,
                                ),
                                contentDescription = null,
                                modifier = Modifier.size(width = 120.dp, height = 180.dp),
                                revealed = revealed,
                            )
                        }
                    }
                }
            }
        }

    @Composable
    private fun WithTestCover(content: @Composable () -> Unit) =
        CompositionLocalProvider(LocalAsyncImagePreviewHandler provides previewHandler, content = content)
}

private val PhoneLightAndDark = listOf(false, true).map { FormFactorVariant(FormFactor.Phone, dark = it) }
