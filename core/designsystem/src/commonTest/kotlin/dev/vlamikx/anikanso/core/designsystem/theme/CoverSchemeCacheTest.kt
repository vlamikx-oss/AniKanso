// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class CoverSchemeCacheTest {

    private val generated = mutableListOf<Pair<Color, ThemeTone>>()

    private fun cache(capacity: Int = 32) = CoverSchemeCache(capacity) { seed, tone ->
        generated += seed to tone
        seedColorScheme(seed, tone.dark)
    }

    @Test
    fun aColourSeenBeforeGivesTheSameScheme() {
        val cache = cache()

        val first = cache.schemeFor(Color.Blue, Light)

        assertSame(first, cache.schemeFor(Color.Blue, Light))
        assertEquals(1, generated.size)
    }

    @Test
    fun theColourTheDarkModeAndPureBlackEachHaveTheirOwnScheme() {
        val cache = cache()
        val keys = listOf(Color.Blue, Color.Red).flatMap { color ->
            listOf(Light, Dark, PureBlack).map { tone -> color to tone }
        }

        repeat(2) { keys.forEach { (color, tone) -> cache.schemeFor(color, tone) } }

        assertEquals(keys, generated)
    }

    @Test
    fun theSchemeUsedLongestAgoMakesRoom() {
        val cache = cache(capacity = 2)
        cache.schemeFor(Color.Red, Light)
        cache.schemeFor(Color.Green, Light)
        cache.schemeFor(Color.Red, Light)
        cache.schemeFor(Color.Blue, Light)
        generated.clear()

        cache.schemeFor(Color.Red, Light)
        cache.schemeFor(Color.Green, Light)

        assertEquals(listOf(Color.Green to Light), generated)
    }

    @Test
    fun theCacheHolds32Schemes() {
        val cache = CoverSchemeCache()
        val colors = List(33) { Color(red = it * 7, green = 90, blue = 120) }
        val first = colors.take(32).map { cache.schemeFor(it, Light) }

        first.forEachIndexed { index, scheme -> assertSame(scheme, cache.schemeFor(colors[index], Light)) }
        cache.schemeFor(colors.last(), Light)

        assertSame(first[1], cache.schemeFor(colors[1], Light))
        assertEquals(false, first[0] === cache.schemeFor(colors[0], Light))
    }
}

private val Light = ThemeTone(dark = false, pureBlack = false)
private val Dark = ThemeTone(dark = true, pureBlack = false)
private val PureBlack = ThemeTone(dark = true, pureBlack = true)
