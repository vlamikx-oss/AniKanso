// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage.ENGLISH
import dev.vlamikx.anikanso.core.model.TitleLanguage.ENGLISH_STYLISED
import dev.vlamikx.anikanso.core.model.TitleLanguage.NATIVE
import dev.vlamikx.anikanso.core.model.TitleLanguage.NATIVE_STYLISED
import dev.vlamikx.anikanso.core.model.TitleLanguage.ROMAJI
import dev.vlamikx.anikanso.core.model.TitleLanguage.ROMAJI_STYLISED
import dev.vlamikx.anikanso.core.testing.FakeConnectivity
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.feature.auth.api.ViewerOption
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.auth.testing.FakeViewerOptions
import dev.vlamikx.anikanso.feature.settings.testing.FakeDeviceSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals

/** What a stored title language ticks, and which picks are written over it. */
@OptIn(ExperimentalCoroutinesApi::class) // `runCurrent`.
class OptionPicksTest {

    private class Row(val stored: TitleLanguage, val ticked: TitleLanguage, val written: Set<TitleLanguage>)

    private val table = listOf(
        Row(ROMAJI, ticked = ROMAJI, written = setOf(ENGLISH, NATIVE)),
        Row(ROMAJI_STYLISED, ticked = ROMAJI, written = setOf(ENGLISH, NATIVE)),
        Row(ENGLISH, ticked = ENGLISH, written = setOf(ROMAJI, NATIVE)),
        Row(ENGLISH_STYLISED, ticked = ENGLISH, written = setOf(ROMAJI, NATIVE)),
        Row(NATIVE, ticked = NATIVE, written = setOf(ROMAJI, ENGLISH)),
        Row(NATIVE_STYLISED, ticked = NATIVE, written = setOf(ROMAJI, ENGLISH)),
    )

    @Test
    fun aStylisedLanguageTicksItsPlainOneAndIsWrittenOnlyOnANewPick() = runViewModelTest {
        assertEquals(TitleLanguage.entries, table.map { it.stored }.sorted())
        for (row in table) {
            assertEquals(row.ticked, row.stored.plain, "${row.stored}")

            val written = listOf(ROMAJI, ENGLISH, NATIVE).filter { picked ->
                val options = FakeViewerOptions()
                val viewModel = SettingsViewModel(
                    FakeSession(LoggedIn),
                    FakeConnectivity(),
                    FakeSettingsViewerRepository(
                        TestViewer.copy(options = TestViewer.options.copy(titleLanguage = row.stored)),
                    ),
                    options,
                    FakeSettingsRepository(),
                    FakeDeviceSettings(),
                )
                runCurrent()
                viewModel.onEvent(SettingsEvent.OptionPicked(ViewerOption.Titles(picked)))
                runCurrent()
                options.asked == listOf<ViewerOption>(ViewerOption.Titles(picked))
            }
            assertEquals(row.written, written.toSet(), "${row.stored}")
        }
    }
}
