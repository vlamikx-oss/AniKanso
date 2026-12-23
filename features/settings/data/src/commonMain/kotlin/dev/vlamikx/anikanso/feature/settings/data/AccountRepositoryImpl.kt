// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.data

import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.optionValues
import dev.vlamikx.anikanso.feature.settings.domain.Account
import dev.vlamikx.anikanso.feature.settings.domain.AccountRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Reads the `viewer` row, which a Sync and a change of a Viewer option keep up to date. */
@ContributesBinding(AppScope::class)
@Inject
internal class AccountRepositoryImpl(private val database: AppDatabase) : AccountRepository {

    override fun account(): Flow<Account?> = database.viewerDao().viewer().map { viewer ->
        viewer?.let { Account(it.name, it.avatarMedium, it.avatarLarge, it.optionValues()) }
    }.distinctUntilChanged()
}
