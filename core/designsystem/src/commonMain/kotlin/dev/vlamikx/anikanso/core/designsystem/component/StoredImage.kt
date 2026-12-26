// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * A picture AniList stores or links to, at one or more sizes, for [CoverImage] to draw. A null URL is a size, or a whole
 * picture, that AniList doesn't have.
 */
@Immutable
class StoredImage private constructor(
    private val sizes: List<StoredSize>,
    /** The picture's main colour, which stands in for it. Null when AniList gives none. */
    internal val color: Color?,
    /** Whether it's the picture of an adult title, which the user may want blurred. */
    internal val isAdult: Boolean,
) {
    /** Whether AniList has this picture at all. */
    val exists: Boolean get() = sizes.isNotEmpty()

    internal val largestUrl: String? get() = sizes.lastOrNull()?.url

    /** The smallest size at least [widthPx] wide, else the largest there is. */
    internal fun urlFor(widthPx: Int): String? =
        (sizes.firstOrNull { it.widthPx >= widthPx } ?: sizes.lastOrNull())?.url

    override fun equals(other: Any?): Boolean =
        other is StoredImage && sizes == other.sizes && color == other.color && isAdult == other.isAdult

    override fun hashCode(): Int = 31 * (31 * sizes.hashCode() + color.hashCode()) + isAdult.hashCode()

    companion object {

        /** The cover of a title. */
        fun cover(medium: String?, large: String?, extraLarge: String?, color: Color?, isAdult: Boolean): StoredImage =
            StoredImage(sizes(MEDIUM to medium, LARGE to large, EXTRA_LARGE to extraLarge), color, isAdult)

        /** The banner of a title, in the [color] of its cover. */
        fun banner(url: String?, color: Color?, isAdult: Boolean): StoredImage =
            StoredImage(sizes(BANNER to url), color, isAdult)

        /**
         * The portrait of a character or a staff member, or the avatar of a user. AniList marks no person as adult, so
         * it's never blurred.
         */
        fun portrait(medium: String?, large: String?): StoredImage =
            StoredImage(sizes(MEDIUM to medium, LARGE to large), color = null, isAdult = false)

        /** The still of a title's trailer, in the [color] of its cover. */
        fun trailer(url: String?, color: Color?, isAdult: Boolean): StoredImage =
            StoredImage(sizes(TRAILER to url), color, isAdult)

        private fun sizes(vararg urls: Pair<Int, String?>): List<StoredSize> =
            urls.mapNotNull { (widthPx, url) -> url?.let { StoredSize(widthPx, it) } }
    }
}

/** One of the sizes a picture is stored at, which are listed from the narrowest to the widest. */
private data class StoredSize(val widthPx: Int, val url: String)

// The widths AniList stores its pictures at, in pixels.
private const val MEDIUM = 100
private const val LARGE = 230
private const val EXTRA_LARGE = 460
private const val BANNER = 1900

// The width of the still YouTube has of every video.
private const val TRAILER = 480
