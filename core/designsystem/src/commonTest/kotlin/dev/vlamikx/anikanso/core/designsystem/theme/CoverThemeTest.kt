// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertSame

@OptIn(ExperimentalTestApi::class)
class CoverThemeTest {

    @Test
    fun aCoverColourReplacesTheAppsColours() {
        val schemes = schemesOf(CoverColor, ThemeMode.Light)

        assertEquals(seedColorScheme(CoverColor, dark = false).primary, schemes.cover.primary)
        assertNotEquals(schemes.app.primary, schemes.cover.primary)
    }

    @Test
    fun aDarkAppHasDarkCoverColours() {
        val schemes = schemesOf(CoverColor, ThemeMode.Dark)

        assertEquals(seedColorScheme(CoverColor, dark = true).surface, schemes.cover.surface)
    }

    @Test
    fun aCoverInPureBlackKeepsTheBlackBackground() {
        val schemes = schemesOf(CoverColor, ThemeMode.Dark, pureBlack = true)

        assertEquals(Color.Black, schemes.app.background)
        assertEquals(Color.Black, schemes.cover.background)
        assertEquals(seedColorScheme(CoverColor, dark = true).primary, schemes.cover.primary)
    }

    @Test
    fun noCoverColourKeepsTheAppsScheme() {
        val schemes = schemesOf(null, ThemeMode.Light)

        assertSame(schemes.app, schemes.cover)
    }

    @Test
    fun theContentKeepsItsStateWhenTheColourArrives() = runComposeUiTest {
        var color by mutableStateOf<Color?>(null)
        val remembered = mutableSetOf<Any>()
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                CoverTheme(color) { remembered += remember { Any() } }
            }
        }

        color = CoverColor
        waitForIdle()

        assertEquals(1, remembered.size)
    }

    private fun schemesOf(cover: Color?, mode: ThemeMode, pureBlack: Boolean = false): Schemes {
        lateinit var app: ColorScheme
        lateinit var inCover: ColorScheme
        runComposeUiTest {
            setContent {
                AniKansoTheme(mode, ColorSource.Vermilion, pureBlack) {
                    app = MaterialTheme.colorScheme
                    CoverTheme(cover) { inCover = MaterialTheme.colorScheme }
                }
            }
        }
        return Schemes(app, inCover)
    }
}

private class Schemes(val app: ColorScheme, val cover: ColorScheme)

private val CoverColor = Color(0xFF1A78BB)
