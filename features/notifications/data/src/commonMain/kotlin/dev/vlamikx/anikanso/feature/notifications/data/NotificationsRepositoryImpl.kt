// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.data

import androidx.room3.withWriteTransaction
import dev.vlamikx.anikanso.core.common.ViewerWork
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.NotificationStateEntity
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.feature.notifications.domain.NotificationsRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlin.time.Clock
import kotlin.time.Instant

/** Keeps what the notifications have told the Viewer in the database, and starts it anew at each login. */
@ContributesBinding(AppScope::class, binding = binding<NotificationsRepository>())
@ContributesIntoSet(AppScope::class, binding = binding<ViewerWork>())
@Inject
internal class NotificationsRepositoryImpl(private val database: AppDatabase, private val clock: Clock) :
    NotificationsRepository,
    ViewerWork {

    private val writeDao = database.notificationStateWriteDao()

    override fun postedThrough(): Flow<Instant?> =
        database.notificationStateDao().states().map { it?.postedThrough }.distinctUntilChanged()

    override suspend fun setPostedThrough(time: Instant) = database.withWriteTransaction {
        // They may have logged out meanwhile, and a Guest has no row.
        if (database.viewerDao().id() == null) return@withWriteTransaction
        writeDao.set(database.notificationStateDao().state()?.copy(postedThrough = time) ?: startingAt(time))
    }

    override suspend fun titleLanguage(): TitleLanguage? = database.viewerDao().viewer().first()?.titleLanguage

    /** Neither an episode that aired before the login nor an older item of the Inbox is news. */
    override suspend fun prepareLogin() = writeDao.set(startingAt(clock.now()))

    private fun startingAt(time: Instant) =
        NotificationStateEntity(postedThrough = time, seenAt = time, inboxFetchedAt = null)
}
