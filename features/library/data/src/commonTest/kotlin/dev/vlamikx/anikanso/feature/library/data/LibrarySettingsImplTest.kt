// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.testing.InMemorySettingsFile
import dev.vlamikx.anikanso.feature.library.domain.LibrarySelection
import dev.vlamikx.anikanso.feature.library.domain.LibrarySort
import dev.vlamikx.anikanso.feature.library.domain.LibrarySortKey
import dev.vlamikx.anikanso.feature.library.domain.LibraryTab
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class LibrarySettingsImplTest {

    private val file = InMemorySettingsFile()

    @Test
    fun itOpensOnAnimeUntilSomethingWasPicked() = runTest {
        assertEquals(LibrarySelection(MediaType.ANIME, emptyMap()), reopened())
    }

    @Test
    fun theTypeAndTheTabOfEachTypeAreKept() = runTest {
        file.withStore { store ->
            val settings = LibrarySettingsImpl(store)
            settings.setType(MediaType.MANGA)
            settings.setTab(MediaType.ANIME, LibraryTab.CustomList("list: Watch with Mum"))
            settings.setTab(MediaType.MANGA, LibraryTab.Status(MediaListStatus.PAUSED))
        }

        assertEquals(
            LibrarySelection(
                type = MediaType.MANGA,
                tabs = mapOf(
                    MediaType.ANIME to LibraryTab.CustomList("list: Watch with Mum"),
                    MediaType.MANGA to LibraryTab.Status(MediaListStatus.PAUSED),
                ),
            ),
            reopened(),
        )
    }

    @Test
    fun everyStatusIsKept() = runTest {
        for (status in MediaListStatus.entries) {
            val tab = LibraryTab.Status(status)
            file.withStore { LibrarySettingsImpl(it).setTab(MediaType.ANIME, tab) }
            assertEquals(tab, reopened().tabs[MediaType.ANIME])
        }
    }

    @Test
    fun everySortIsKeptBothWays() = runTest {
        for (key in LibrarySortKey.entries) {
            for (reversed in listOf(true, false)) {
                val sort = LibrarySort(key, reversed)
                file.withStore { LibrarySettingsImpl(it).setSort(sort) }
                assertEquals(sort, reopened().sort)
            }
        }
    }

    private suspend fun reopened() = file.withStore { LibrarySettingsImpl(it).selection().first() }
}
