// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import dev.vlamikx.anikanso.core.designsystem.motion.CoverFlight
import dev.vlamikx.anikanso.core.designsystem.motion.Flying
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme

/**
 * Whether [CoverImage] blurs the pictures of adult titles: the user's Setting, which the Composition root provides. It
 * is on until someone says otherwise, so nothing adult shows by mistake.
 */
val LocalBlurAdultCovers = staticCompositionLocalOf { true }

/**
 * Draws a picture from AniList, such as a cover, a banner, a portrait or an avatar, cropped to [shape] (ADR-0077).
 *
 * It fills the space [modifier] gives it, which has to be limited both ways, and loads the smallest stored size that is
 * sharp there. The picture's colour, or a neutral tone, shows until it's loaded, and stays when it can't be.
 *
 * An adult title's picture is blurred while [LocalBlurAdultCovers] is on. [revealed] shows it sharp anyway, at once.
 * A cover with a [flight] flies between the screens that show it.
 */
@Composable
fun CoverImage(
    image: StoredImage,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = CoverShape,
    revealed: Boolean = false,
    flight: CoverFlight? = null,
) {
    val blurred = image.isAdult && LocalBlurAdultCovers.current && !revealed
    Flying(flight, shape) { flying ->
        BoxWithConstraints(
            modifier
                .then(flying)
                .clip(shape)
                .background(image.color ?: MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            check(constraints.hasBoundedWidth && constraints.hasBoundedHeight) {
                "Give the CoverImage a width and a height"
            }
            // A picture this small can't be seen, and Coil refuses to load one without a width or a height.
            if (constraints.maxWidth == 0 || constraints.maxHeight == 0) return@BoxWithConstraints

            // The key keeps a list's reused item from showing its last picture while this one loads.
            key(image) {
                val shown = remember { ShownPicture(flight) }
                AsyncImage(
                    model = imageRequest(
                        image.urlFor(constraints.maxWidth),
                        constraints,
                        fadeIn = shown.painter == null,
                    ),
                    contentDescription = contentDescription,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (blurred) Modifier.coverBlur(minOf(maxWidth, maxHeight), shape) else Modifier),
                    transform = shown.keep,
                    contentScale = ContentScale.Crop,
                )
            }
        }
    }
}

/**
 * Loads [url], decoded for the size [constraints] allow. [fadeIn] counts when a load starts, so a change of it alone,
 * once the picture is there, loads nothing.
 */
@Composable
private fun imageRequest(url: String?, constraints: Constraints, fadeIn: Boolean): ImageRequest {
    val context = LocalPlatformContext.current
    return remember(context, url, constraints.maxWidth, constraints.maxHeight) {
        ImageRequest.Builder(context)
            .data(url)
            .size(constraints.maxWidth, constraints.maxHeight)
            // Coil leaves the fade out for a picture from its memory cache.
            .crossfade(fadeIn)
            .build()
    }
}

/**
 * The picture a [CoverImage] shows. A resized one loads again, for its new size: the one shown stays until the new one
 * replaces it, or for good when that can't be loaded, as while offline.
 */
private class ShownPicture(private val flight: CoverFlight?) {
    /** It starts with the one its cover had on the screen before. */
    var painter: Painter? = flight?.picture
        private set(value) {
            field = value
            flight?.picture = value
        }

    val keep: (AsyncImagePainter.State) -> AsyncImagePainter.State = { state ->
        when (state) {
            is AsyncImagePainter.State.Success -> state.also { painter = it.painter }
            is AsyncImagePainter.State.Loading -> state.copy(painter = painter)
            is AsyncImagePainter.State.Error -> state.copy(painter = painter)
            is AsyncImagePainter.State.Empty -> state
        }
    }
}

/** One call, which `BlurRadiusSpec.uniform` can replace once Compose draws it on the desktop (CMP-10799, ADR-0077). */
private fun Modifier.coverBlur(shorterSide: Dp, shape: Shape): Modifier =
    blur(shorterSide / BLUR_FRACTION, BlurredEdgeTreatment(shape))

/** The blur's radius is this part of the picture's shorter side: a quarter. */
private const val BLUR_FRACTION = 4

private val CoverShape = RoundedCornerShape(AniKansoTheme.sizes.coverCorner)

/** A banner, covers in a list's two sizes and as a poster, and avatars: loaded, blurred and without a picture. */
@FormFactorPreviews
@Composable
internal fun CoverImagePreview() {
    val spacing = AniKansoTheme.spacing
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.medium)) {
                CoverImage(
                    image = StoredImage.banner(PREVIEW_URL, PreviewColor, isAdult = false),
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                    shape = RectangleShape,
                )
                PreviewCovers(previewCover(PREVIEW_URL, isAdult = false))
                PreviewCovers(previewCover(PREVIEW_URL, isAdult = true))
                PreviewCovers(previewCover(url = null, isAdult = false))
                WrappingRow(Modifier.padding(horizontal = spacing.medium)) {
                    listOf(PREVIEW_URL, null).forEach { url ->
                        val avatar = StoredImage.portrait(medium = url, large = url)
                        CoverImage(avatar, contentDescription = null, Modifier.size(96.dp), shape = CircleShape)
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewCovers(cover: StoredImage) {
    WrappingRow(Modifier.padding(horizontal = AniKansoTheme.spacing.medium)) {
        CoverImage(cover, contentDescription = null, Modifier.size(width = 40.dp, height = 56.dp))
        CoverImage(cover, contentDescription = null, Modifier.size(width = 72.dp, height = 104.dp))
        CoverImage(
            cover,
            contentDescription = null,
            Modifier.size(AniKansoTheme.sizes.posterWidth, height = 192.dp),
        )
    }
}

private fun previewCover(url: String?, isAdult: Boolean) =
    StoredImage.cover(medium = url, large = url, extraLarge = url, color = PreviewColor, isAdult = isAdult)

/** Never loaded: a preview has no network, and the screenshot test draws a picture of its own instead. */
private const val PREVIEW_URL = "https://example.com/cover.png"

private val PreviewColor = Color(0xFF1A78BB)
