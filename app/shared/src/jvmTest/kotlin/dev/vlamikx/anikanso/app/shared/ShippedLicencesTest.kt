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

    /** What the MIT and BSD licences ask for: the notice itself, not the place their general texts leave for it. */
    @Test
    fun everyLicenceHasTheCopyrightNoticeOfItsLibrary() = runTest {
        val texts = libraries().associate { library ->
            library.uniqueId to library.licenses.joinToString { it.licenseContent.orEmpty() }
        }

        assertEquals(emptySet(), texts.filterValues { "Copyright (c) <year>" in it }.keys)
        assertContains(texts.getValue("com.github.ajalt.colormath:colormath"), "Copyright 2021 AJ Alt")
    }

    private suspend fun definitions() = LicenceBindings.provideShippedLicences().read()

    private suspend fun libraries() = Libs.Builder().withJson(definitions().libraries).build().libraries
}
