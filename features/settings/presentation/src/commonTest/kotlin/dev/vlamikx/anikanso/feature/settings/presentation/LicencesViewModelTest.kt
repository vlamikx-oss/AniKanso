// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.feature.settings.domain.LicenceDefinitions
import dev.vlamikx.anikanso.feature.settings.domain.ShippedLicences
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals

class LicencesViewModelTest {

    @Test
    fun aniKansoComesFirstThenEveryLibraryByName() = runViewModelTest {
        viewModel().test {
            assertEquals(LicencesState(), awaitState())

            val libraries = awaitState().libraries
            assertEquals(listOf("AniKanso", "Activity", "okio"), libraries.map { it.name })
            assertEquals(listOf("1.2.0", "1.13.1", null), libraries.map { it.artifactVersion })
        }
    }

    @Test
    fun eachHasTheTextOfItsLicence() = runViewModelTest {
        viewModel().test {
            awaitState()

            val texts = awaitState().libraries.map { library -> library.licenses.map { it.name to it.licenseContent } }
            assertEquals(
                listOf(
                    listOf("GNU General Public License v3.0 or later" to "The text of the GPL"),
                    listOf("MIT License" to "Permission is <hereby> granted"),
                    listOf("Apache License 2.0" to "TERMS AND CONDITIONS"),
                ),
                texts,
            )
        }
    }

    @Test
    fun aClickOpensTheLicencesOfALibraryAndClosingReturnsToTheList() = runViewModelTest {
        val viewModel = viewModel()

        viewModel.test {
            awaitState()
            val library = awaitState().libraries.last()

            viewModel.onEvent(LicencesEvent.LibraryClicked(library.uniqueId))
            assertEquals(library, awaitState().open)
            viewModel.onEvent(LicencesEvent.LicenceClosed)
            assertEquals(null, awaitState().open)
        }
    }

    @Test
    fun theBackButtonLeavesTheList() = runViewModelTest {
        val viewModel = viewModel()

        viewModel.test {
            awaitState()
            awaitState()

            viewModel.onEvent(LicencesEvent.BackClicked)
            assertEquals(LicencesSideEffect.GoBack, awaitSideEffect())
        }
    }

    /** Every State is logged in a debug build. */
    @Test
    fun theStateIsLoggedWithoutTheTextsOfTheLicences() {
        assertEquals("LicencesState(libraries=4, open=null)", LicencesState(PreviewLibraries).toString())
    }

    private fun TestScope.viewModel() = LicencesViewModel(
        FakeShippedLicences,
        BuildInfo(
            debug = false,
            offlineSample = false,
            aniListClientId = "1",
            versionName = "1.2.0",
            versionCode = 1_002_000,
        ),
        TestDispatcherProvider(StandardTestDispatcher(testScheduler)),
    )
}

/** Two libraries, in the form AboutLibraries' plugin writes: by ID, with what the build leaves out missing. */
private val FakeShippedLicences = ShippedLicences {
    LicenceDefinitions(
        appLicence = "The text of the GPL",
        libraries = """
            {
              "libraries": [
                { "uniqueId": "a.b:okio", "name": "okio", "developers": [], "licenses": ["Apache-2.0"] },
                {
                  "uniqueId": "c.d:activity",
                  "artifactVersion": "1.13.1",
                  "name": "Activity",
                  "website": "https://example.org",
                  "developers": [{ "name": "Someone" }],
                  "organization": { "name": "A project" },
                  "licenses": ["MIT"]
                }
              ],
              "licenses": {
                "Apache-2.0": {
                  "content": "TERMS AND CONDITIONS",
                  "hash": "Apache-2.0",
                  "spdxId": "Apache-2.0",
                  "name": "Apache License 2.0"
                },
                "MIT": {
                  "content": "Permission is <hereby> granted",
                  "hash": "MIT",
                  "url": "https://example.org/mit",
                  "name": "MIT License"
                }
              }
            }
        """.trimIndent(),
    )
}
