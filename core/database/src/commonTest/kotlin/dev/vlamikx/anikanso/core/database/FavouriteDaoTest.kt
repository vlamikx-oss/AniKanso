// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FavouriteDaoTest {

    @Test
    fun mediaComeInTheViewersOrderAndAdultOnesOnlyWhenShown() = runFavouriteTest { database ->
        database.catalogueDao().upsert(
            media = listOf(1, 2, 3).map { fullMedia.copy(id = it, type = MediaType.ANIME, isAdult = it == 2) },
        )
        database.favouriteWriteDao().replace(FavouriteKind.ANIME, listOf(3, 2, 1), fetchedAt = TestStart)

        suspend fun ids(showAdult: Boolean) = database.favouriteDao().media(MediaType.ANIME, showAdult).ids()
        assertEquals(listOf(3, 2, 1), ids(showAdult = true))
        assertEquals(listOf(3, 1), ids(showAdult = false))
        assertEquals(listOf(3, 2), database.favouriteDao().media(MediaType.ANIME, showAdult = true, limit = 2).ids())
        assertEquals(emptyList(), database.favouriteDao().media(MediaType.MANGA, showAdult = true).ids())
        assertEquals(3, database.favouriteDao().count(FavouriteKind.ANIME))
    }

    @Test
    fun peopleOfEachKindAreTheirOwnThoughTheIdsOverlap() = runFavouriteTest { database ->
        database.catalogueDao().upsert(
            people = PersonKind.entries.flatMap { kind ->
                listOf(1, 2).map { PersonCard(kind, id = it, name = PersonName(full = "$kind $it")) }
            },
        )
        database.favouriteWriteDao().replace(FavouriteKind.CHARACTER, listOf(2, 1), fetchedAt = TestStart)
        database.favouriteWriteDao().replace(FavouriteKind.STUDIO, listOf(1), fetchedAt = TestStart)

        suspend fun names(kind: PersonKind) = database.favouriteDao().people(kind).first().map { it.nameFull }
        assertEquals(listOf("CHARACTER 2", "CHARACTER 1"), names(PersonKind.CHARACTER))
        assertEquals(emptyList(), names(PersonKind.STAFF))
        assertEquals(listOf("STUDIO 1"), names(PersonKind.STUDIO))
    }

    @Test
    fun somethingIsAFavouriteOfItsOwnKindAlone() = runFavouriteTest { database ->
        database.favouriteWriteDao().replace(FavouriteKind.STAFF, listOf(2, 1), fetchedAt = null)

        assertEquals(true, database.favouriteDao().isFavourite(FavouriteKind.STAFF, 1).first())
        assertEquals(false, database.favouriteDao().isFavourite(FavouriteKind.STUDIO, 1).first())
        assertEquals(listOf(2, 1), database.favouriteDao().ids(FavouriteKind.STAFF))
    }

    @Test
    fun aKindIsReplacedWholeAndTheOthersStay() = runFavouriteTest { database ->
        database.catalogueDao().upsert(media = listOf(1, 2, 3).map { fullMedia.copy(id = it, type = MediaType.ANIME) })
        database.favouriteWriteDao().replace(FavouriteKind.ANIME, listOf(1, 2), fetchedAt = null)
        database.favouriteWriteDao().replace(FavouriteKind.STAFF, listOf(9), fetchedAt = null)
        assertNull(database.favouriteDao().fetchedAt(FavouriteKind.ANIME).first())

        database.favouriteWriteDao().replace(FavouriteKind.ANIME, listOf(3, 1), fetchedAt = TestStart)

        assertEquals(listOf(3, 1), database.favouriteDao().media(MediaType.ANIME, showAdult = false).ids())
        assertEquals(1, database.favouriteDao().count(FavouriteKind.STAFF))
        assertEquals(TestStart, database.favouriteDao().fetchedAt(FavouriteKind.ANIME).first())
        assertEquals(listOf(FavouriteSyncEntity(FavouriteKind.ANIME, TestStart)), database.favouriteDao().syncs())
    }

    private suspend fun Flow<List<MediaEntity>>.ids() = first().map { it.id }

    private fun runFavouriteTest(test: suspend (AppDatabase) -> Unit): TestResult = runTest {
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        test(database)
        database.close()
    }
}
