// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsStoreTest {

    private val greeting = Setting(name = "greeting", default = "hello", encode = { it }, decode = { it })

    @Test
    fun aFileThatCannotBeReadReadsAsTheDefaultAndTheValueStillFollowsTheFileOnceItCanBe() = runTest {
        val store =
            SettingsStore(FileReadableOnTheSecondTry(mutablePreferencesOf(stringPreferencesKey("greeting") to "ahoy")))

        val values = store.value(greeting).take(2).toList()

        assertEquals(listOf("hello", "ahoy"), values)
    }
}

/** A settings file whose first read fails, as a disk can for a moment, and which reads [contents] after that. */
private class FileReadableOnTheSecondTry(contents: Preferences) : DataStore<Preferences> {
    private var reads = 0

    override val data: Flow<Preferences> = flow {
        if (reads++ == 0) throw IOException("The disk is busy.")
        emit(contents)
    }

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        transform(emptyPreferences())
}
