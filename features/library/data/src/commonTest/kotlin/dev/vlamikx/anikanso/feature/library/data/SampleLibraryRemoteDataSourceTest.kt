// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.vlamikx.anikanso.core.testing.TestStart
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals

class SampleLibraryRemoteDataSourceTest {

    private val remote = SampleLibraryRemoteDataSource(SampleData(TestStart, TimeZone.UTC))

    @Test
    fun itsPagesGiveTheWholeLibraryTheLastChangedFirst() = runTest {
        val pages = buildList {
            do {
                val page = remote.page(viewerId = 7, page = size + 1).getOrThrow()
                add(page)
            } while (page.hasNext)
        }

        val entries = pages.flatMap { it.entries }
        val chunks = MediaType.entries.map { remote.chunk(viewerId = 7, it, chunk = 1).getOrThrow() }
        assertEquals(chunks.flatMap { it.entries }.toSet(), entries.toSet())
        assertEquals(entries.size, entries.toSet().size)
        assertEquals(entries.sortedByDescending { it.entry.updatedAt }, entries)
        assertEquals(List(pages.size - 1) { 50 }, pages.dropLast(1).map { it.entries.size })
    }
}
