// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test

/**
 * The desktop app speaks the system's language: the JVM's default locale, which comes from `LANG` on Linux, picks the
 * Compose resources (ADR-0015).
 */
@OptIn(ExperimentalTestApi::class)
class SettingsScreenLocaleTest {
    private val systemLocale = Locale.getDefault()

    @AfterTest
    fun restoreLocale() = Locale.setDefault(systemLocale)

    @Test
    fun aGermanSystemGetsGermanStrings() = settingsIn(Locale.GERMANY) {
        onNodeWithText("Einstellungen").assertExists()
        onNodeWithText("Dunkel").assertExists()
    }

    @Test
    fun aLanguageWithoutTranslationsGetsEnglish() = settingsIn(Locale.JAPAN) {
        onNodeWithText("Settings").assertExists()
        onNodeWithText("Dark").assertExists()
    }

    private fun settingsIn(locale: Locale, assertions: ComposeUiTest.() -> Unit) {
        Locale.setDefault(locale)
        runComposeUiTest {
            setContent {
                AniKansoTheme(colorSource = ColorSource.Vermilion) {
                    SettingsScreen(
                        state = SettingsState(
                            guest = true,
                            version = PREVIEW_VERSION,
                            choices = DefaultChoices,
                        ),
                        onEvent = {
                        },
                    )
                }
            }
            assertions()
        }
    }
}
