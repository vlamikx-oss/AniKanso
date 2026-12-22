// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactor
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorVariant
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.WithTestCover
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** [CoverImage] with a picture of our own, which Coil's preview handler gives it instead of loading one. */
class CoverImageScreenshotTest : ScreenshotTest() {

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
}

private val PhoneLightAndDark = listOf(false, true).map { FormFactorVariant(FormFactor.Phone, dark = it) }
