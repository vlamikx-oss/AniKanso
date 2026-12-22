// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.testing.screenshot

import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePainter
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import coil3.compose.asPainter
import coil3.request.NullRequestData
import coil3.request.SuccessResult

/**
 * Gives every `CoverImage` in [content] that has a URL one picture of our own, and loads nothing. It needs
 * `captureFormFactors(inspectionMode = true)`, where Coil asks its preview handler for pictures.
 */
@OptIn(ExperimentalCoilApi::class)
@Composable
fun WithTestCover(content: @Composable () -> Unit) {
    // Below API 35 Robolectric draws no blur, and the goldens would show an adult cover sharp without a word.
    check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) { "This Android draws no blurred cover" }
    CompositionLocalProvider(LocalAsyncImagePreviewHandler provides TestCoverHandler, content = content)
}

private val TestCover = checkNotNull(ScreenshotTest::class.java.getResourceAsStream("/test-cover.png")).use { file ->
    BitmapFactory.decodeStream(file).asImage()
}

@OptIn(ExperimentalCoilApi::class)
private val TestCoverHandler = AsyncImagePreviewHandler { _, request ->
    if (request.data == NullRequestData) {
        AsyncImagePainter.State.Loading(painter = null)
    } else {
        AsyncImagePainter.State.Success(TestCover.asPainter(request.context), SuccessResult(TestCover, request))
    }
}
