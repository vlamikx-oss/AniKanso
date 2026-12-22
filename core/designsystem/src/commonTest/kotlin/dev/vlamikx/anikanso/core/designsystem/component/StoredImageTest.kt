// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Which stored size a picture loads, for the width it's drawn at (ADR-0077). */
class StoredImageTest {

    @Test
    fun aCoverLoadsTheSmallestSizeThatStaysSharp() {
        val cover = StoredImage.cover(medium = "100", large = "230", extraLarge = "460", color = null, isAdult = false)

        listOf(
            Case("a Compact cover on a phone", widthDp = 40, density = PHONE, loads = "230"),
            Case("a Standard cover on a phone", widthDp = 72, density = PHONE, loads = "230"),
            Case("an Airs today cover on a phone", widthDp = 112, density = PHONE, loads = "460"),
            Case("a poster on a phone", widthDp = 128, density = PHONE, loads = "460"),
            Case("the hero on a phone", widthDp = 120, density = PHONE, loads = "460"),
            Case("a Compact cover on a desktop", widthDp = 40, density = 1f, loads = "100"),
            Case("a Standard cover on a desktop", widthDp = 72, density = 1f, loads = "100"),
            Case("as wide as medium", widthDp = 100, density = 1f, loads = "100"),
            Case("a pixel wider than medium", widthDp = 101, density = 1f, loads = "230"),
            Case("as wide as large", widthDp = 230, density = 1f, loads = "230"),
            Case("a pixel wider than large", widthDp = 231, density = 1f, loads = "460"),
            Case("wider than every size", widthDp = 1000, density = 1f, loads = "460"),
        ).forEach { it.check(cover) }
    }

    @Test
    fun aPortraitLoadsLargeWhereMediumIsTooSmall() {
        val portrait = StoredImage.portrait(medium = "100", large = "230")

        listOf(
            Case("Profile's avatar on a phone", widthDp = 96, density = PHONE, loads = "230"),
            Case("a person's portrait on a phone", widthDp = 112, density = PHONE, loads = "230"),
            Case("Profile's avatar on a desktop", widthDp = 96, density = 1f, loads = "100"),
        ).forEach { it.check(portrait) }
    }

    @Test
    fun aSizeAniListLacksIsPassedOver() {
        val withoutLarge = StoredImage.cover("100", large = null, extraLarge = "460", color = null, isAdult = false)
        val mediumOnly = StoredImage.cover("100", large = null, extraLarge = null, color = null, isAdult = false)

        assertEquals("460", withoutLarge.urlFor(widthPx = 200))
        assertEquals("100", mediumOnly.urlFor(widthPx = 200))
    }

    @Test
    fun aBannerHasOneSize() {
        val banner = StoredImage.banner("banner", color = null, isAdult = false)

        assertEquals("banner", banner.urlFor(widthPx = 400))
        assertEquals("banner", banner.urlFor(widthPx = 3000))
    }

    @Test
    fun aPictureAniListLacksLoadsNothing() {
        assertNull(StoredImage.portrait(medium = null, large = null).urlFor(widthPx = 100))
        assertNull(StoredImage.banner(null, color = null, isAdult = false).urlFor(widthPx = 100))
    }

    private class Case(val name: String, val widthDp: Int, val density: Float, val loads: String) {
        fun check(image: StoredImage) = assertEquals(loads, image.urlFor((widthDp * density).roundToInt()), name)
    }
}

/** The density of a common phone. */
private const val PHONE = 2.625f
