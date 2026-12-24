// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.data

import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.optionValues
import dev.vlamikx.anikanso.feature.settings.domain.SettingsViewer
import dev.vlamikx.anikanso.feature.settings.domain.SettingsViewerRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Reads the `viewer` row, which a Sync and a change of a Viewer option keep up to date. */
@ContributesBinding(AppScope::class)
@Inject
internal class SettingsViewerRepositoryImpl(private val database: AppDatabase) : SettingsViewerRepository {

    override fun viewer(): Flow<SettingsViewer?> = database.viewerDao().viewer().map { viewer ->
        viewer?.let { SettingsViewer(it.name, it.avatarMedium, it.avatarLarge, it.optionValues()) }
    }.distinctUntilChanged()
}
