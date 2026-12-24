// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.ViewerOptionValues
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Who the Viewer is and what they chose on AniList, for every `data` Layer. */
@Dao
interface ViewerDao {

    /** The Viewer, or null for a Guest. */
    @Query("SELECT * FROM viewer")
    fun viewer(): Flow<ViewerEntity?>

    /** The Viewer's id, or null for a Guest. */
    @Query("SELECT id FROM viewer")
    suspend fun id(): Int?
}

/** The Viewer options that every screen follows, now and each time they change. A Guest gets the Guest's. */
fun ViewerDao.optionValues(): Flow<ViewerOptionValues> =
    viewer().map { it?.optionValues() ?: ViewerOptionValues.Guest }.distinctUntilChanged()

/** Writes the `viewer` table, which only `auth` does (`[AF-ARCH-16]`). */
@Dao
abstract class ViewerWriteDao {

    /** Stores [viewer] as the one Viewer. */
    @Transaction
    open suspend fun replace(viewer: ViewerEntity) {
        deleteOthers(viewer.id)
        upsert(viewer)
    }

    // One Viewer option each, which the Viewer changed. The rest of the row stays, and so does another Viewer's.

    @Query("UPDATE viewer SET titleLanguage = :language WHERE id = :id")
    abstract suspend fun setTitleLanguage(id: Int, language: TitleLanguage)

    @Query("UPDATE viewer SET staffNameLanguage = :language WHERE id = :id")
    abstract suspend fun setStaffNameLanguage(id: Int, language: StaffNameLanguage)

    @Query("UPDATE viewer SET scoreFormat = :format WHERE id = :id")
    abstract suspend fun setScoreFormat(id: Int, format: ScoreFormat)

    @Query("UPDATE viewer SET displayAdultContent = :shown WHERE id = :id")
    abstract suspend fun setDisplayAdultContent(id: Int, shown: Boolean)

    @Query("DELETE FROM viewer WHERE id != :id")
    protected abstract suspend fun deleteOthers(id: Int)

    @Upsert
    protected abstract suspend fun upsert(viewer: ViewerEntity)
}
