// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import com.mikepenz.aboutlibraries.Libs
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** What the build wrote for the desktop's licences list. */
class ShippedLicencesTest {

    @Test
    fun listsWhatTheDesktopShipsAndNothingElse() = runTest {
        val libraries = libraries().map { it.uniqueId }

        assertContains(libraries, "io.coil-kt.coil3:coil-compose")
        // On the desktop alone, then on Android alone, and a test's.
        assertContains(libraries, "org.purejava:secret-service")
        assertEquals(emptyList(), libraries.filter { it.startsWith("androidx.work:") })
        assertEquals(emptyList(), libraries.filter { it.endsWith("-test") })
    }

    @Test
    fun everyLicenceComesWithItsText() = runTest {
        for (library in libraries()) {
            assertEquals(true, library.licenses.isNotEmpty(), library.uniqueId)
            assertEquals(true, library.licenses.none { it.licenseContent.isNullOrBlank() }, library.uniqueId)
        }
        assertContains(definitions().appLicence, "GNU GENERAL PUBLIC LICENSE")
    }

    private suspend fun definitions() = LicenceBindings.provideShippedLicences().read()

    private suspend fun libraries() = Libs.Builder().withJson(definitions().libraries).build().libraries
}
